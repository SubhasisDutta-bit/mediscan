package com.mediscan.view;

import com.mediscan.dao.HealthIssueDAO;
import com.mediscan.dao.MemberDAO;
import com.mediscan.model.HealthIssue;
import com.mediscan.model.Member;

import javax.swing.*;
import javax.swing.SwingWorker;
import java.awt.*;
import java.time.*;
import java.time.temporal.WeekFields;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;

public class IssuesTimelineCard extends JPanel {

	private final MemberDAO memberDao = new MemberDAO();
	private final HealthIssueDAO issueDao = new HealthIssueDAO();

	private final ZoneId zone = ZoneId.systemDefault();

	private final JComboBox<MemberItem> cbMember = new JComboBox<>();
	private final JComboBox<String> cbRange = new JComboBox<>(
			new String[] { "Last 4 weeks", "Last 8 weeks", "Last 12 weeks" });
	private final JButton btnRefresh = new JButton("Refresh");
	private final ChartCanvas chart = new ChartCanvas();

	private String userId; // set via ctor

	public IssuesTimelineCard(String userId) {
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

	public void reload() {
		loadMembers();
		refreshData();
	}

	/* ---------- UI ---------- */

	private void buildUI() {
		setLayout(new BorderLayout());
		setBorder(BorderFactory.createTitledBorder("Issues — Weekly timeline"));

		JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
		cbMember.setPreferredSize(new Dimension(220, cbMember.getPreferredSize().height));
		top.add(new JLabel("Member:"));
		top.add(cbMember);
		top.add(new JLabel("Range:"));
		top.add(cbRange);
		top.add(btnRefresh);
		add(top, BorderLayout.NORTH);

		chart.setPreferredSize(new Dimension(420, 200));
		add(chart, BorderLayout.CENTER);

		btnRefresh.addActionListener(e -> refreshData());
		cbRange.addActionListener(e -> refreshData());
		cbMember.addActionListener(e -> refreshData());
	}

	private void loadMembers() {
		cbMember.removeAllItems();
		cbMember.addItem(MemberItem.all());

		List<Member> list;
		try {
			list = (userId != null) ? memberDao.listActiveMemByUserId(userId) : memberDao.listActiveOrdered();
		} catch (Exception ex) {
			list = Collections.emptyList();
		}
		for (Member m : list) {
			String label = (m.getFullName() != null && !m.getFullName().isBlank()) ? m.getFullName()
					: ("Member #" + m.getId());
			cbMember.addItem(MemberItem.of(m.getId(), label));
		}
		cbMember.setSelectedIndex(0);
		cbMember.setRenderer(new DefaultListCellRenderer() {
			@Override
			public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSel,
					boolean focus) {
				JLabel lbl = (JLabel) super.getListCellRendererComponent(list, value, index, isSel, focus);
				if (value instanceof MemberItem mi)
					lbl.setText(mi.label);
				return lbl;
			}
		});
	}

	/* ---------- Data ---------- */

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
				
				int weeks = switch (String.valueOf(cbRange.getSelectedItem())) {
				case "Last 8 weeks" -> 8;
				case "Last 12 weeks" -> 12;
				default -> 4;
				};

				// Window: from Monday N-1 weeks ago to end of this week (exclusive)
				WeekFields wf = WeekFields.ISO;
				LocalDate today = LocalDate.now(zone);
				LocalDate thisWeekMon = today.with(wf.dayOfWeek(), 1);
				LocalDate startWeekMon = thisWeekMon.minusWeeks(weeks - 1);
				LocalDate windowStart = startWeekMon;
				LocalDate windowEndExclusive = thisWeekMon.plusWeeks(1);

				// Pull issues
				MemberItem sel = (MemberItem) cbMember.getSelectedItem();
				List<HealthIssue> issues;
				try {
					if (sel != null && sel.isAll) {
						issues = issueDao.listByUserBetween(userId, windowStart.atStartOfDay(zone).toInstant(),
								windowEndExclusive.atStartOfDay(zone).toInstant());
					} else {
						if (sel == null)
							return null;
						issues = issueDao.listByMemberBetween(sel.memberId, windowStart.atStartOfDay(zone).toInstant(),
								windowEndExclusive.atStartOfDay(zone).toInstant());
					}
				} catch (Exception e) {
					issues = Collections.emptyList();
				}

				// Prepare buckets: Monday of each week
				Map<LocalDate, Integer> countsByWeek = new LinkedHashMap<>();
				for (int i = 0; i < weeks; i++) {
					if (isCancelled()) return null;
					countsByWeek.put(startWeekMon.plusWeeks(i), 0);
				}

				for (HealthIssue hi : issues) {
					if (isCancelled()) return null;
					
					if (hi.getOccurredAt() == null)
						continue;
					LocalDate d = hi.getOccurredAt().atZone(zone).toLocalDate();
					LocalDate wk = d.with(wf.dayOfWeek(), 1); // Monday
					if (countsByWeek.containsKey(wk)) {
						countsByWeek.put(wk, countsByWeek.get(wk) + 1);
					}
				}

				List<String> labels = countsByWeek.keySet().stream().map(dt -> dt.getMonthValue() + "/" + dt.getDayOfMonth()) // "M/d"
						.collect(Collectors.toList());
				List<Integer> values = new ArrayList<>(countsByWeek.values());

				// Store results for UI update
				chartData = new ChartData(labels, values);
				return null;
			}
			
			@Override
			protected void done() {
				if (isCancelled()) return;
				
				try {
					get(); // Check for exceptions
					
					// Update chart on EDT
					if (chartData != null) {
						chart.setBars(chartData.labels, chartData.values);
					}
				} catch (Exception e) {
					System.err.println("Error refreshing issues timeline: " + e.getMessage());
				}
			}
		};
		
		currentWorker.execute();
	}
	
	private ChartData chartData;
	private static class ChartData {
		final List<String> labels;
		final List<Integer> values;
		
		ChartData(List<String> labels, List<Integer> values) {
			this.labels = labels;
			this.values = values;
		}
	}

	/* ---------- Helpers ---------- */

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

	/* ---------- THEME-AWARE BAR CHART ---------- */

	private static class ChartCanvas extends JPanel {
		private List<String> labels = List.of();
		private List<Integer> values = List.of();

		void setBars(List<String> labels, List<Integer> values) {
			this.labels = (labels != null) ? labels : List.of();
			this.values = (values != null) ? values : List.of();
			repaint();
		}

		// ---- theme helpers ----
		private boolean isDark() {
			try {
				return com.formdev.flatlaf.FlatLaf.isLafDark();
			} catch (Throwable t) {
				Color bg = UIManager.getColor("Panel.background");
				if (bg == null)
					return false;
				int y = (int) (0.2126 * bg.getRed() + 0.7152 * bg.getGreen() + 0.0722 * bg.getBlue());
				return y < 128;
			}
		}

		private Color axisColor() {
			Color c = UIManager.getColor("Label.foreground");
			return c != null ? c : (isDark() ? Color.WHITE : Color.DARK_GRAY);
		}

		private Color bgColor() {
			Color c = UIManager.getColor("Panel.background");
			return c != null ? c : (isDark() ? new Color(32, 32, 32) : new Color(250, 250, 250));
		}

		private Color frameColor() {
			Color c = UIManager.getColor("Component.borderColor");
			return c != null ? c : (isDark() ? new Color(70, 70, 70) : new Color(210, 210, 210));
		}

		private Color gridColor() {
			return isDark() ? new Color(70, 70, 70) : new Color(230, 230, 230);
		}

		private Color barColor() {
			return isDark() ? new Color(130, 177, 255) : new Color(66, 165, 245);
		}

		@Override
		protected void paintComponent(Graphics g0) {
			super.paintComponent(g0);
			Graphics2D g = (Graphics2D) g0.create();
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

			int w = getWidth(), h = getHeight();
			int padL = 40, padR = 10, padT = 10, padB = 34;
			int px = padL, py = padT, pw = Math.max(1, w - padL - padR), ph = Math.max(1, h - padT - padB);

			g.setColor(bgColor());
			g.fillRect(px, py, pw, ph);
			g.setColor(frameColor());
			g.drawRect(px, py, pw, ph);

			if (labels.isEmpty() || values.isEmpty()) {
				g.setColor(axisColor());
				String msg = "No data";
				int sw = g.getFontMetrics().stringWidth(msg);
				g.drawString(msg, px + (pw - sw) / 2, py + ph / 2);
				g.dispose();
				return;
			}

			int n = Math.min(labels.size(), values.size());
			int maxV = values.stream().filter(Objects::nonNull).mapToInt(Integer::intValue).max().orElse(1);
			if (maxV <= 0)
				maxV = 1;

			// y grid with nice steps
			int step = niceStep(maxV);
			g.setFont(g.getFont().deriveFont(11f));
			for (int v = 0; v <= maxV; v += step) {
				int gy = py + (int) Math.round((maxV - v) / (double) maxV * ph);
				g.setColor(gridColor());
				g.drawLine(px, gy, px + pw, gy);
				g.setColor(axisColor());
				String lbl = String.valueOf(v);
				int sw = g.getFontMetrics().stringWidth(lbl);
				g.drawString(lbl, px - 6 - sw, gy + 4);
			}

			int slotW = (int) Math.floor(pw / (double) n);
			int barW = Math.max(10, slotW - 10);

			for (int i = 0; i < n; i++) {
				int v = (values.get(i) != null ? values.get(i) : 0);
				int xCenter = px + (int) Math.round((i + 0.5) * slotW);
				int bx = xCenter - barW / 2;
				int bh = (int) Math.round(v / (double) maxV * ph);
				int by = py + ph - bh;

				g.setColor(barColor());
				g.fillRoundRect(bx, by, barW, bh, 6, 6);

				g.setColor(axisColor());
				String xl = labels.get(i);
				int sw = g.getFontMetrics().stringWidth(xl);
				g.drawString(xl, xCenter - sw / 2, py + ph + 18);
			}

			g.dispose();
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
