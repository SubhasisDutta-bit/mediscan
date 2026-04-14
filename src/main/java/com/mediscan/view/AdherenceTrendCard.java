package com.mediscan.view;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.SwingWorker;

import com.mediscan.dao.MedicationDAO;
import com.mediscan.dao.MedicationDoseTimeDAO;
import com.mediscan.dao.MedicationIntakeLogDAO;
import com.mediscan.dao.MemberDAO;
import com.mediscan.model.Medication;
import com.mediscan.model.Member;

public class AdherenceTrendCard extends JPanel {

	// ---- DAOs ----
	private final MemberDAO memberDao = new MemberDAO();
	private final MedicationDAO medDao = new MedicationDAO();
	private final MedicationDoseTimeDAO doseDao = new MedicationDoseTimeDAO();
	private final MedicationIntakeLogDAO intakeDao = new MedicationIntakeLogDAO();

	// ---- Time/config ----
	private static final int TAKEN_WINDOW_MIN = 30; // counts as "Taken" if logged within ±30 min of scheduled time
	private final ZoneId zone = ZoneId.systemDefault();

	// ---- Inputs ----
	private String userId; // set via ctor or setter

	// ---- UI ----
	private final JComboBox<MemberItem> cbMember = new JComboBox<>();
	private final JComboBox<String> cbRange = new JComboBox<>(
			new String[] { "Last 7 days", "Last 14 days", "Last 30 days" });
	private final JComboBox<String> cbMetric = new JComboBox<>(new String[] { "Adherence %", "Counts" });
	private final JButton btnRefresh = new JButton("Refresh");
	private final ChartCanvas chart = new ChartCanvas();

	public AdherenceTrendCard(String userId) {
		this.userId = userId;
		buildUI();
		loadMembers();
		refreshData();
	}

	public void setUserId(String userId) {
		this.userId = userId;
		loadMembers();
		refreshData();
	}

	/** Public hook so Dashboard can refresh after data changes elsewhere. */
	public void reload() {
		loadMembers();
		refreshData();
	}

	// ---------------- UI ----------------

	private void buildUI() {
		setLayout(new BorderLayout());
		setBorder(BorderFactory.createTitledBorder("Trends"));

		JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
		cbMember.setPreferredSize(new Dimension(220, cbMember.getPreferredSize().height));
		top.add(new JLabel("Member:"));
		top.add(cbMember);
		top.add(new JLabel("Range:"));
		top.add(cbRange);
		top.add(new JLabel("Metric:"));
		top.add(cbMetric);
		top.add(btnRefresh);
		add(top, BorderLayout.NORTH);

		chart.setPreferredSize(new Dimension(420, 200));
		add(chart, BorderLayout.CENTER);

		// events
		btnRefresh.addActionListener(e -> refreshData());
		cbRange.addActionListener(e -> refreshData());
		cbMetric.addActionListener(e -> refreshData());
		cbMember.addActionListener(e -> refreshData());
	}

	private void loadMembers() {
		cbMember.removeAllItems();

		// All members sentinel
		MemberItem all = MemberItem.all();
		cbMember.addItem(all);

		List<Member> list;
		try {
			if (userId != null)
				list = memberDao.listActiveMemByUserId(userId);
			else
				list = memberDao.listActiveOrdered();
		} catch (Exception ex) {
			list = new ArrayList<>();
		}
		for (Member m : list) {
			String name = (m.getFullName() != null && !m.getFullName().isBlank()) ? m.getFullName()
					: ("Member #" + m.getId());
			cbMember.addItem(MemberItem.of(m.getId(), name));
		}
		cbMember.setSelectedIndex(0);
		cbMember.setRenderer(new DefaultListCellRenderer() {
			@Override
			public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSel,
					boolean cellHasFocus) {
				JLabel lbl = (JLabel) super.getListCellRendererComponent(list, value, index, isSel, cellHasFocus);
				if (value instanceof MemberItem mi)
					lbl.setText(mi.label);
				return lbl;
			}
		});
	}

	// ---------------- Data & Chart ----------------

	private javax.swing.Timer debounceTimer;
	private SwingWorker<Void, Void> currentWorker;

	private void refreshData() {
		// Cancel any existing worker
		if (currentWorker != null && !currentWorker.isDone()) {
			currentWorker.cancel(true);
		}
		
		// Cancel debounce timer
		if (debounceTimer != null) {
			debounceTimer.stop();
		}
		
		// Debounce: delay execution to batch rapid changes
		debounceTimer = new javax.swing.Timer(150, e -> {
			debounceTimer.stop();
			doRefreshData();
		});
		debounceTimer.setRepeats(false);
		debounceTimer.start();
	}
	
	private void doRefreshData() {
		// Cancel any existing worker
		if (currentWorker != null && !currentWorker.isDone()) {
			currentWorker.cancel(true);
		}
		
		currentWorker = new SwingWorker<Void, Void>() {
			@Override
			protected Void doInBackground() throws Exception {
				if (isCancelled()) return null;
				
				// date window
				int days = switch (String.valueOf(cbRange.getSelectedItem())) {
				case "Last 14 days" -> 14;
				case "Last 30 days" -> 30;
				default -> 7;
				};
				LocalDate end = LocalDate.now(zone);
				LocalDate start = end.minusDays(days - 1);

				// members (all or specific)
				MemberItem sel = (MemberItem) cbMember.getSelectedItem();
				List<Long> memberIds = new ArrayList<>();
				if (sel != null && sel.isAll) {
					try {
						List<Member> ms = (userId != null) ? memberDao.listActiveMemByUserId(userId)
								: memberDao.listActiveOrdered();
						for (Member m : ms) {
							if (isCancelled()) return null;
							memberIds.add(m.getId());
						}
					} catch (Exception ignore) {
					}
				} else if (sel != null) {
					memberIds.add(sel.memberId);
				}

				boolean useCounts = "Counts".equals(cbMetric.getSelectedItem());

				List<LocalDate> xs = new ArrayList<>();
				List<Double> yPct = new ArrayList<>();
				List<Integer> cTaken = new ArrayList<>();
				List<Integer> cMissed = new ArrayList<>();
				List<Integer> cUpcoming = new ArrayList<>();

				LocalDate today = LocalDate.now(zone);
				LocalTime nowLt = LocalTime.now(zone);

				for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
					if (isCancelled()) return null;
					
					int scheduled = 0, taken = 0, missed = 0, upcoming = 0;

					for (Long memberId : memberIds) {
						if (isCancelled()) return null;
						
						List<Medication> meds = safe(() -> medDao.listByMember(memberId), List.of());
						for (Medication m : meds) {
							if (isCancelled()) return null;
							
							if (m.isPrn())
								continue;
							if (m.getStartDate() != null && m.getStartDate().isAfter(d))
								continue;
							if (m.getEndDate() != null && m.getEndDate().isBefore(d))
								continue;

							List<LocalTime> times = safe(() -> doseDao.listTimes(m.getId()), List.of());
							for (LocalTime t : times) {
								scheduled++;
								boolean isTaken;
								try {
									isTaken = intakeDao.hasIntakeNearTime(m.getId(), d, t, zone, TAKEN_WINDOW_MIN);
								} catch (Exception ex) {
									isTaken = false;
								}
								if (isTaken) {
									taken++;
									continue;
								}

								if (d.isBefore(today)) {
									missed++;
								} else if (d.isEqual(today)) {
									if (t.isBefore(nowLt))
										missed++;
									else
										upcoming++;
								} else {
									upcoming++;
								}
							}
						}
					}

					xs.add(d);
					if (!useCounts) {
						yPct.add(scheduled > 0 ? (taken * 100.0) / scheduled : null);
					} else {
						cTaken.add(taken);
						cMissed.add(missed);
						cUpcoming.add(upcoming);
					}
				}

				// Store results for UI update in done()
				chartData = new ChartData(xs, yPct, cTaken, cMissed, cUpcoming, !useCounts);
				return null;
			}
			
			@Override
			protected void done() {
				if (isCancelled()) return;
				
				try {
					get(); // Check for exceptions
					
					// Update chart on EDT
					if (chartData != null) {
						if (chartData.usePercent) {
							chart.setSeriesPercent(chartData.xs, chartData.yPct);
						} else {
							chart.setSeriesCounts(chartData.xs, chartData.cTaken, chartData.cMissed, chartData.cUpcoming);
						}
					}
				} catch (Exception e) {
					System.err.println("Error refreshing adherence data: " + e.getMessage());
				}
			}
		};
		
		currentWorker.execute();
	}
	
	private ChartData chartData;
	private static class ChartData {
		final List<LocalDate> xs;
		final List<Double> yPct;
		final List<Integer> cTaken, cMissed, cUpcoming;
		final boolean usePercent;
		
		ChartData(List<LocalDate> xs, List<Double> yPct, List<Integer> cTaken, 
				  List<Integer> cMissed, List<Integer> cUpcoming, boolean usePercent) {
			this.xs = xs;
			this.yPct = yPct;
			this.cTaken = cTaken;
			this.cMissed = cMissed;
			this.cUpcoming = cUpcoming;
			this.usePercent = usePercent;
		}
	}

	// --- small safety wrappers ---
	private static <T> T safe(Callable<T> c, T fallback) {
		try {
			return c.call();
		} catch (Exception e) {
			return fallback;
		}
	}

	private static boolean safeBool(Callable<Boolean> c) {
		try {
			return c.call();
		} catch (Exception e) {
			return false;
		}
	}

	// --- Member combo item ---
	private static class MemberItem {
		final Long memberId;
		final String label;
		final boolean isAll;

		static MemberItem all() {
			return new MemberItem(null, "All members", true);
		}

		static MemberItem of(Long id, String label) {
			return new MemberItem(id, label, false);
		}

		private MemberItem(Long id, String label, boolean isAll) {
			this.memberId = id;
			this.label = label;
			this.isAll = isAll;
		}

		@Override
		public String toString() {
			return label;
		}
	}

	private static class ChartCanvas extends JPanel {
		enum Mode {
			PERCENT_LINE, COUNTS_STACKED
		}

		private Mode mode = Mode.PERCENT_LINE;

		private java.util.List<java.time.LocalDate> xDates = java.util.List.of();
		// percent
		private java.util.List<Double> yPercent = java.util.List.of();
		// counts
		private java.util.List<Integer> cTaken = java.util.List.of(), cMissed = java.util.List.of(),
				cUpcoming = java.util.List.of();
		
		// Cached graphics calculations to avoid recalculation on every repaint
		private int cachedWidth = -1, cachedHeight = -1;
		private java.awt.geom.Path2D cachedPath = null;
		private int cachedMaxY = -1;
		private boolean sizeChanged = false;

		/* ---------- THEME-AWARE COLORS ---------- */
		private boolean isDark() {
			try {
				return com.formdev.flatlaf.FlatLaf.isLafDark();
			} catch (Throwable t) {
				java.awt.Color bg = javax.swing.UIManager.getColor("Panel.background");
				if (bg == null)
					return false;
				int y = (int) (0.2126 * bg.getRed() + 0.7152 * bg.getGreen() + 0.0722 * bg.getBlue());
				return y < 128;
			}
		}

		private java.awt.Color axisColor() {
			java.awt.Color c = javax.swing.UIManager.getColor("Label.foreground");
			return c != null ? c : (isDark() ? java.awt.Color.WHITE : java.awt.Color.DARK_GRAY);
		}

		private java.awt.Color bgColor() {
			java.awt.Color c = javax.swing.UIManager.getColor("Panel.background");
			return c != null ? c : (isDark() ? new java.awt.Color(32, 32, 32) : new java.awt.Color(250, 250, 250));
		}

		private java.awt.Color frameColor() {
			java.awt.Color c = javax.swing.UIManager.getColor("Component.borderColor");
			return c != null ? c : (isDark() ? new java.awt.Color(70, 70, 70) : new java.awt.Color(210, 210, 210));
		}

		private java.awt.Color gridColor() {
			return isDark() ? new java.awt.Color(70, 70, 70) : new java.awt.Color(230, 230, 230);
		}

		private java.awt.Color lineBlue() {
			return isDark() ? new java.awt.Color(130, 177, 255) : new java.awt.Color(33, 150, 243);
		}

		private java.awt.Color greenTaken() {
			return isDark() ? new java.awt.Color(129, 199, 132) : new java.awt.Color(67, 160, 71);
		}

		private java.awt.Color redMissed() {
			return isDark() ? new java.awt.Color(255, 138, 128) : new java.awt.Color(239, 83, 80);
		}

		private java.awt.Color grayUpcoming() {
			// Use light blue for better visibility instead of gray
			return isDark() ? new java.awt.Color(100, 181, 246) : new java.awt.Color(33, 150, 243);
		}

		/* ---------- PUBLIC API ---------- */
		void setSeriesPercent(java.util.List<java.time.LocalDate> x, java.util.List<Double> y) {
			this.mode = Mode.PERCENT_LINE;
			this.xDates = x != null ? x : java.util.List.of();
			this.yPercent = y != null ? y : java.util.List.of();
			// Clear cache when data changes
			cachedWidth = cachedHeight = -1;
			cachedPath = null;
			repaint();
		}

		void setSeriesCounts(java.util.List<java.time.LocalDate> x, java.util.List<Integer> taken,
				java.util.List<Integer> missed, java.util.List<Integer> upcoming) {
			this.mode = Mode.COUNTS_STACKED;
			this.xDates = x != null ? x : java.util.List.of();
			this.cTaken = taken != null ? taken : java.util.List.of();
			this.cMissed = missed != null ? missed : java.util.List.of();
			this.cUpcoming = upcoming != null ? upcoming : java.util.List.of();
			// Clear cache when data changes
			cachedWidth = cachedHeight = -1;
			cachedMaxY = -1;
			repaint();
		}

		/* ---------- PAINT ---------- */
		@Override
		protected void paintComponent(java.awt.Graphics g0) {
			super.paintComponent(g0);
			java.awt.Graphics2D g = (java.awt.Graphics2D) g0.create();
			g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);

			int w = getWidth(), h = getHeight();
			// Only recalculate if size changed
			sizeChanged = (w != cachedWidth || h != cachedHeight);
			cachedWidth = w;
			cachedHeight = h;
			
			int padL = 50, padR = 14, padT = 10, padB = 28;
			int px = padL, py = padT, pw = Math.max(1, w - padL - padR), ph = Math.max(1, h - padT - padB);

			g.setColor(bgColor());
			g.fillRect(px, py, pw, ph);
			g.setColor(frameColor());
			g.drawRect(px, py, pw, ph);

			if (xDates.isEmpty()) {
				g.dispose();
				return;
			}

			if (mode == Mode.PERCENT_LINE)
				drawPercentLine(g, px, py, pw, ph);
			else
				drawCountsBars(g, px, py, pw, ph);

			g.dispose();
		}

		private void drawPercentLine(java.awt.Graphics2D g, int px, int py, int pw, int ph) {
			g.setFont(g.getFont().deriveFont(11f));
			for (int yy = 0; yy <= 100; yy += 25) {
				int gy = py + (int) Math.round((100 - yy) / 100.0 * ph);
				g.setColor(gridColor());
				g.drawLine(px, gy, px + pw, gy);
				g.setColor(axisColor());
				String lbl = yy + "%";
				int sw = g.getFontMetrics().stringWidth(lbl);
				g.drawString(lbl, px - 6 - sw, gy + 4);
			}
			drawXTicks(g, px, py, pw, ph);

			int n = xDates.size();
			// Cache path calculation if data hasn't changed and size hasn't changed
			if (cachedPath == null || sizeChanged) {
				cachedPath = new java.awt.geom.Path2D.Double();
				boolean started = false;
				for (int i = 0; i < n; i++) {
					Double val = (i < yPercent.size() ? yPercent.get(i) : null);
					int xx = px + (n == 1 ? pw / 2 : (int) Math.round(i / (double) (n - 1) * pw));
					if (val == null) {
						started = false;
						continue;
					}
					int yy = py + (int) Math.round((100.0 - clamp(val, 0, 100)) / 100.0 * ph);
					if (!started) {
						cachedPath.moveTo(xx, yy);
						started = true;
					} else
						cachedPath.lineTo(xx, yy);
				}
			}
			g.setStroke(new java.awt.BasicStroke(2f));
			g.setColor(lineBlue());
			g.draw(cachedPath);

			for (int i = 0; i < n; i++) {
				Double val = (i < yPercent.size() ? yPercent.get(i) : null);
				if (val == null)
					continue;
				int xx = px + (n == 1 ? pw / 2 : (int) Math.round(i / (double) (n - 1) * pw));
				int yy = py + (int) Math.round((100.0 - clamp(val, 0, 100)) / 100.0 * ph);
				g.setColor(java.awt.Color.WHITE);
				g.fillOval(xx - 3, yy - 3, 6, 6);
				g.setColor(lineBlue());
				g.drawOval(xx - 3, yy - 3, 6, 6);
			}
		}

		private void drawCountsBars(java.awt.Graphics2D g, int px, int py, int pw, int ph) {
			int n = xDates.size();
			// Cache maxY calculation if data hasn't changed
			if (cachedMaxY < 0) {
				int maxY = 0;
				for (int i = 0; i < n; i++) {
					int t = getInt(cTaken, i) + getInt(cMissed, i) + getInt(cUpcoming, i);
					if (t > maxY)
						maxY = t;
				}
				if (maxY == 0)
					maxY = 1;
				cachedMaxY = maxY;
			}
			int maxY = cachedMaxY;

			g.setFont(g.getFont().deriveFont(11f));
			int step = niceStep(maxY);
			for (int v = 0; v <= maxY; v += step) {
				int gy = py + (int) Math.round((maxY - v) / (double) maxY * ph);
				g.setColor(gridColor());
				g.drawLine(px, gy, px + pw, gy);
				g.setColor(axisColor());
				String lbl = String.valueOf(v);
				int sw = g.getFontMetrics().stringWidth(lbl);
				g.drawString(lbl, px - 6 - sw, gy + 4);
			}
			drawXTicks(g, px, py, pw, ph);

			int barW = Math.max(6, (int) Math.floor(pw / (double) Math.max(1, n)) - 6);

			for (int i = 0; i < n; i++) {
				int xxCenter = px + (n == 1 ? pw / 2 : (int) Math.round(i / (double) (n - 1) * pw));
				int bx = xxCenter - barW / 2;
				int yBase = py + ph;

				int hUpcoming = (int) Math.round(getInt(cUpcoming, i) / (double) maxY * ph);
				g.setColor(grayUpcoming());
				g.fillRoundRect(bx, yBase - hUpcoming, barW, hUpcoming, 6, 6);
				yBase -= hUpcoming;

				int hMissed = (int) Math.round(getInt(cMissed, i) / (double) maxY * ph);
				g.setColor(redMissed());
				g.fillRect(bx, yBase - hMissed, barW, hMissed);
				yBase -= hMissed;

				int hTaken = (int) Math.round(getInt(cTaken, i) / (double) maxY * ph);
				g.setColor(greenTaken());
				g.fillRect(bx, yBase - hTaken, barW, hTaken);
			}

			// legend
			int ly = py + ph + 16;
			int lx = px + pw - 210;
			g.setColor(greenTaken());
			g.fillRect(lx, ly - 10, 10, 10);
			g.setColor(axisColor());
			g.drawString("Taken", lx + 14, ly);
			g.setColor(redMissed());
			g.fillRect(lx + 70, ly - 10, 10, 10);
			g.setColor(axisColor());
			g.drawString("Missed", lx + 84, ly);
			g.setColor(grayUpcoming());
			g.fillRect(lx + 150, ly - 10, 10, 10);
			g.setColor(axisColor());
			g.drawString("Upcoming", lx + 164, ly);
		}

		private void drawXTicks(java.awt.Graphics2D g, int px, int py, int pw, int ph) {
			int n = xDates.size();
			int[] idx = { 0, n / 2, n - 1 };
			g.setColor(axisColor());
			for (int i : idx) {
				if (i < 0 || i >= n)
					continue;
				int xx = px + (n == 1 ? pw / 2 : (int) Math.round(i / (double) (n - 1) * pw));
				String lbl = xDates.get(i).toString().substring(5); // "MM-dd"
				int sw = g.getFontMetrics().stringWidth(lbl);
				g.drawString(lbl, xx - sw / 2, py + ph + 18);
			}
		}

		private static double clamp(double v, double lo, double hi) {
			return Math.max(lo, Math.min(hi, v));
		}

		private static int getInt(java.util.List<Integer> list, int i) {
			return (i >= 0 && i < list.size() && list.get(i) != null) ? list.get(i) : 0;
		}

		private static int niceStep(int maxY) {
			if (maxY <= 5)
				return 1;
			if (maxY <= 10)
				return 2;
			if (maxY <= 25)
				return 5;
			if (maxY <= 50)
				return 10;
			if (maxY <= 100)
				return 20;
			return 50;
		}
	}
}
