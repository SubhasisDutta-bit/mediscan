package com.mediscan.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import javax.swing.SwingUtilities;

import com.mediscan.AppState;
import com.mediscan.dao.MedicationDAO;
import com.mediscan.dao.MedicationDoseTimeDAO;
import com.mediscan.dao.MedicationIntakeLogDAO;
import com.mediscan.dao.MemberDAO;
import com.mediscan.model.Medication;
import com.mediscan.model.Member;
import com.mediscan.model.Principal;

import java.awt.Component;

public class DashboardPanel extends JPanel {

	private static final long serialVersionUID = -8362530782449451832L;

	// ==== DAOs ====
	private final MemberDAO memberDao = new MemberDAO();
	private final MedicationDAO medDao = new MedicationDAO();
	private final MedicationDoseTimeDAO doseDao = new MedicationDoseTimeDAO();
	private final MedicationIntakeLogDAO intakeDao = new MedicationIntakeLogDAO();

	// ==== Time config ====
	private final ZoneId zone = ZoneId.systemDefault();
	private static final int TAKEN_WINDOW_MIN = 30;
	private static final int DUE_NOW_WINDOW_MIN = 15;

	// Track last date to detect day changes for automatic refresh
	private LocalDate lastLoadedDate = LocalDate.now();
	private javax.swing.Timer dateChangeTimer;

	// Background loading
	private SwingWorker<Void, Void> currentLoader;
	private JPanel loadingPlaceholder;
	private final JPanel contentPanel;

	// ==== UI refs (core cards only) ====
	private final JPanel todaysRemindersCard;
	private JPanel remindersChipsRow;
	private JLabel memberNamesLabel;
	private final AdherenceTrendCard trendCard;
	private final MedicationCostsDonutChart costDonutChart;
	private final BmiCompactGraphCard bmiCompactGraph;

	// Nav callback
	public interface NavHandler {
		void goToTodaySchedule();
	}

	// Quick action callback to navigate to any panel
	public interface QuickActionHandler {
		void navigateTo(String route);
	}

	private NavHandler navHandler;
	private QuickActionHandler quickActionHandler;

	public void setNavHandler(NavHandler h) {
		this.navHandler = h;
	}

	public void setQuickActionHandler(QuickActionHandler h) {
		this.quickActionHandler = h;
	}

	// ==== ctor ====
	public DashboardPanel(Principal principal) {
		setLayout(new BorderLayout());
		setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

		String userId = getCurrentUserId();

		// --- Initialize core cards only ---
		todaysRemindersCard = buildTodaysRemindersCard();
		trendCard = new AdherenceTrendCard(userId);
		bmiCompactGraph = new BmiCompactGraphCard(principal);
		costDonutChart = new MedicationCostsDonutChart(userId);

		// Content panel — actual cards are added inside startBackgroundLoad()
		contentPanel = new JPanel(new BorderLayout());
		add(contentPanel, BorderLayout.CENTER);

		// Show loading placeholder and start background loading
		showLoadingPlaceholder();
		startBackgroundLoad();
		startDateChangeTimer();
	}

	/**
	 * Shows a loading placeholder while data loads in the background.
	 */
	private void showLoadingPlaceholder() {
		if (loadingPlaceholder == null) {
			loadingPlaceholder = new JPanel(new BorderLayout());
			loadingPlaceholder.setOpaque(false);

			JLabel loadingLabel = new JLabel("Loading dashboard data...", SwingConstants.CENTER);
			loadingLabel.setFont(loadingLabel.getFont().deriveFont(Font.PLAIN, 14f));
			loadingLabel.setForeground(new Color(100, 100, 100));
			loadingPlaceholder.add(loadingLabel, BorderLayout.CENTER);
		}

		contentPanel.removeAll();
		contentPanel.add(loadingPlaceholder, BorderLayout.CENTER);
		contentPanel.revalidate();
		contentPanel.repaint();
	}

	/**
	 * Builds a simple titled card panel (no collapsible behavior).
	 */
	private JPanel buildTitledCard(String title, JComponent inner) {
		JPanel card = AppTheme.createCardPanel(title);
		card.add(inner, BorderLayout.CENTER);
		return card;
	}

	/**
	 * Starts background loading of dashboard data. All heavy DB queries run off the
	 * EDT, then UI is assembled on the EDT.
	 */
	private void startBackgroundLoad() {
		if (currentLoader != null && !currentLoader.isDone()) {
			currentLoader.cancel(true);
		}

		currentLoader = new SwingWorker<Void, Void>() {
			@Override
			protected Void doInBackground() throws Exception {
				if (isCancelled())
					return null;
				return null;
			}

			@Override
			protected void done() {
				if (isCancelled())
					return;

				try {
					// ---- Build clean, single-column vertical layout ----
					JPanel content = new JPanel();
					content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
					content.setOpaque(false);

					// --- Quick Actions bar at the top ---
					content.add(buildQuickActionsBar());
					content.add(Box.createVerticalStrut(12));

					// Row 1: Reminders + Adherence Trend (side by side)
					JPanel row1 = new JPanel(new GridLayout(1, 2, 12, 0));
					row1.setOpaque(false);
					row1.setMaximumSize(new Dimension(Integer.MAX_VALUE, 300));
					row1.add(buildTitledCard("📋 Today's Reminders", todaysRemindersCard));
					row1.add(buildTitledCard("📈 Adherence Trend", trendCard));
					content.add(row1);
					content.add(Box.createVerticalStrut(10));

					// Row 2: BMI + Costs (side by side)
					JPanel row2 = new JPanel(new GridLayout(1, 2, 12, 0));
					row2.setOpaque(false);
					row2.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1200));
					row2.add(buildTitledCard("📊 BMI Tracking", bmiCompactGraph));
					row2.add(buildTitledCard("💰 Medication Costs", costDonutChart));
					content.add(row2);
					content.add(Box.createVerticalStrut(10));

					// Wrap in scroll pane
					JScrollPane scrollPane = new JScrollPane(content);
					scrollPane.setBorder(null);
					scrollPane.getVerticalScrollBar().setUnitIncrement(16);
					scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);

					// Replace loading placeholder with actual content
					contentPanel.removeAll();
					contentPanel.add(scrollPane, BorderLayout.CENTER);
					SwingUtilities.invokeLater(() -> {
						contentPanel.revalidate();
						contentPanel.repaint();
					});

					// Trigger data loading for cards
					SwingUtilities.invokeLater(() -> {
						loadDashboardData();
					});

				} catch (Exception e) {
					System.err.println("Error updating dashboard UI: " + e.getMessage());
					e.printStackTrace();
				}
			}
		};

		currentLoader.execute();
	}

	/**
	 * Build a quick-actions bar with buttons for common tasks.
	 */
	private JPanel buildQuickActionsBar() {
		JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
		bar.setOpaque(false);
		bar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 50));
		bar.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));

		JLabel title = new JLabel("Quick Actions:");
		title.setFont(AppTheme.getSubHeaderFont());
		bar.add(title);

		bar.add(makeQuickButton("📷 Scan Prescription", "Prescriptions", AppTheme.PRIMARY));
		bar.add(makeQuickButton("💊 Medication Plan", "Medication Plan", AppTheme.SUCCESS));
		bar.add(makeQuickButton("📅 Today's Schedule", "Today's Schedule", AppTheme.WARNING));
		bar.add(makeQuickButton("🩺 Health Profile", "Health Profile", AppTheme.INFO));
		bar.add(makeQuickButton("👥 Members", "Members", new Color(144, 82, 199)));

		return bar;
	}

	private JButton makeQuickButton(String label, String route, Color bg) {
		JButton btn = new JButton(label);
		btn.setBackground(bg);
		btn.setForeground(Color.WHITE);
		btn.setFocusPainted(false);
		btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		btn.putClientProperty("JButton.buttonType", "roundRect");
		btn.addActionListener(_ -> {
			if (quickActionHandler != null)
				quickActionHandler.navigateTo(route);
		});
		return btn;
	}

	/**
	 * Loads dashboard data. Called after UI is ready.
	 */
	private void loadDashboardData() {
		setIgnoreRepaint(true);

		try {
			refreshTodaysRemindersCard();
			if (trendCard != null)
				trendCard.reload();
			if (costDonutChart != null)
				costDonutChart.reload();
			if (bmiCompactGraph != null)
				bmiCompactGraph.refreshData();
		} finally {
			setIgnoreRepaint(false);
			SwingUtilities.invokeLater(() -> {
				revalidate();
				repaint();
			});
		}
	}

	/**
	 * Start timer to detect date changes and refresh dashboard metrics
	 */
	private void startDateChangeTimer() {
		dateChangeTimer = new javax.swing.Timer(60000, e -> {
			LocalDate today = LocalDate.now(zone);
			if (!today.equals(lastLoadedDate)) {
				lastLoadedDate = today;
				reload();
			}
		});
		dateChangeTimer.start();
	}

	@Override
	public void removeNotify() {
		super.removeNotify();
		if (dateChangeTimer != null) {
			dateChangeTimer.stop();
		}
		if (currentLoader != null && !currentLoader.isDone()) {
			currentLoader.cancel(true);
		}
	}

	/**
	 * Public hook to refresh after data changes.
	 */
	public void reload() {
		if (contentPanel != null && contentPanel.getComponentCount() > 0
				&& !contentPanel.getComponent(0).equals(loadingPlaceholder)) {
			SwingWorker<Void, Void> reloadWorker = new SwingWorker<Void, Void>() {
				@Override
				protected Void doInBackground() throws Exception {
					return null;
				}

				@Override
				protected void done() {
					if (!isCancelled()) {
						loadDashboardData();
					}
				}
			};
			reloadWorker.execute();
		} else {
			startBackgroundLoad();
		}
	}

	// ==== Card builders ====

	private JPanel buildTodaysRemindersCard() {
		JPanel card = new JPanel(new BorderLayout());
		card.setOpaque(false);

		// Member names label
		memberNamesLabel = new JLabel("", SwingConstants.LEFT);
		memberNamesLabel.setFont(memberNamesLabel.getFont().deriveFont(Font.ITALIC, 11f));
		memberNamesLabel.setForeground(new Color(100, 100, 100));
		memberNamesLabel.setBorder(BorderFactory.createEmptyBorder(5, 12, 5, 12));
		card.add(memberNamesLabel, BorderLayout.NORTH);

		// 2×2 chip grid
		remindersChipsRow = new JPanel(new GridLayout(2, 2, 12, 12));
		remindersChipsRow.setOpaque(false);
		remindersChipsRow.add(makeChip("Overdue", new Color(183, 28, 28), new Color(255, 235, 238)));
		remindersChipsRow.add(makeChip("Due now", new Color(0, 0, 0), new Color(255, 249, 196)));
		remindersChipsRow.add(makeChip("Upcoming", new Color(33, 33, 33), Color.WHITE));
		remindersChipsRow.add(makeChip("Taken", new Color(27, 94, 32), new Color(232, 245, 233)));

		card.add(remindersChipsRow, BorderLayout.CENTER);

		// View All link
		JLabel lnk = new JLabel("<html><u>View All →</u></html>");
		lnk.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		lnk.setForeground(AppTheme.PRIMARY);
		lnk.setBorder(BorderFactory.createEmptyBorder(4, 10, 8, 10));
		lnk.addMouseListener(new java.awt.event.MouseAdapter() {
			@Override
			public void mouseClicked(java.awt.event.MouseEvent e) {
				if (navHandler != null)
					navHandler.goToTodaySchedule();
			}
		});
		JPanel south = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
		south.setOpaque(false);
		south.add(lnk);
		card.add(south, BorderLayout.SOUTH);

		return card;
	}

	// ==== Logic ====

	private static class TodayStats {
		int overdue, dueNow, upcoming, taken;
	}

	private static class ReminderCardData {
		final TodayStats stats;
		final java.util.List<String> membersWithReminders;
		final Member selectedMember;

		ReminderCardData(TodayStats stats, java.util.List<String> membersWithReminders, Member selectedMember) {
			this.stats = stats;
			this.membersWithReminders = membersWithReminders;
			this.selectedMember = selectedMember;
		}
	}

	private void refreshTodaysRemindersCard() {
		SwingWorker<ReminderCardData, Void> statsWorker = new SwingWorker<ReminderCardData, Void>() {
			@Override
			protected ReminderCardData doInBackground() throws Exception {
				TodayStats total = new TodayStats();

				String userId = getCurrentUserId();
				if (userId == null) {
					return new ReminderCardData(total, new java.util.ArrayList<>(), null);
				}

				Member selectedMember = AppState.get().getSelectedMember();

				java.util.List<Member> membersToProcess = new java.util.ArrayList<>();

				if (selectedMember != null && selectedMember.getId() != null) {
					membersToProcess.add(selectedMember);
				} else {
					List<Member> members = memberDao.listActiveMemByUserId(userId);

					Member selfMember = AppState.get().getCurrentUserSelfMember();
					if (selfMember != null) {
						boolean selfMemberExists = members.stream().anyMatch(m -> m.getId() != null
								&& selfMember.getId() != null && m.getId().equals(selfMember.getId()));

						if (!selfMemberExists) {
							members.add(0, selfMember);
						}
					}

					membersToProcess.addAll(members);
				}

				java.util.List<String> membersWithReminders = new java.util.ArrayList<>();
				for (Member m : membersToProcess) {
					if (m.getId() == null)
						continue;
					if (isCancelled()) {
						return new ReminderCardData(total, membersWithReminders, selectedMember);
					}

					TodayStats s = calcTodayStats(m.getId());
					int memberTotal = s.overdue + s.dueNow + s.upcoming + s.taken;
					if (memberTotal > 0) {
						String memberName = m.getFullName() != null ? m.getFullName() : ("Member #" + m.getId());
						membersWithReminders.add(memberName);
					}
					total.overdue += s.overdue;
					total.dueNow += s.dueNow;
					total.upcoming += s.upcoming;
					total.taken += s.taken;
				}

				return new ReminderCardData(total, membersWithReminders, selectedMember);
			}

			@Override
			protected void done() {
				if (isCancelled())
					return;

				try {
					ReminderCardData data = get();

					if (data.membersWithReminders == null || data.membersWithReminders.isEmpty()) {
						if (data.selectedMember != null) {
							String memberName = data.selectedMember.getFullName() != null
									? data.selectedMember.getFullName()
									: ("Member #" + data.selectedMember.getId());
							memberNamesLabel.setText("For: " + memberName + " (no reminders)");
						} else {
							memberNamesLabel.setText("No scheduled reminders for today");
						}
						memberNamesLabel.setForeground(new Color(150, 150, 150));
					} else if (data.membersWithReminders.size() == 1) {
						memberNamesLabel.setText("For: " + data.membersWithReminders.get(0));
						memberNamesLabel.setForeground(new Color(100, 100, 100));
					} else {
						memberNamesLabel
								.setText("For: All Family (" + String.join(", ", data.membersWithReminders) + ")");
						memberNamesLabel.setForeground(new Color(100, 100, 100));
					}

					updateChipCounts(remindersChipsRow, data.stats);
					lastLoadedDate = LocalDate.now(zone);

				} catch (Exception e) {
					System.err.println("Error updating reminders card: " + e.getMessage());
				}
			}
		};

		statsWorker.execute();
	}

	private TodayStats calcTodayStats(long memberId) {
		TodayStats s = new TodayStats();
		LocalDate today = LocalDate.now(zone);
		LocalTime nowLt = LocalTime.now(zone);

		List<Medication> meds = medDao.listByMember(memberId);
		for (Medication m : meds) {
			if (m.isPrn())
				continue;
			if (m.getStartDate() != null && m.getStartDate().isAfter(today))
				continue;
			if (m.getEndDate() != null && m.getEndDate().isBefore(today))
				continue;

			List<LocalTime> times;
			try {
				times = doseDao.listTimes(m.getId());
			} catch (Exception ex) {
				continue;
			}

			for (LocalTime t : times) {
				boolean taken;
				try {
					taken = intakeDao.hasIntakeNearTime(m.getId(), today, t, zone, TAKEN_WINDOW_MIN);
				} catch (Exception ignore) {
					taken = false;
				}

				if (taken) {
					s.taken++;
					continue;
				}

				long diffMin = Duration.between(t, nowLt).toMinutes();
				if (Math.abs(diffMin) <= DUE_NOW_WINDOW_MIN)
					s.dueNow++;
				else if (nowLt.isAfter(t))
					s.overdue++;
				else
					s.upcoming++;
			}
		}
		return s;
	}

	private JPanel makeChip(String title, Color fg, Color bg) {
		JPanel p = new JPanel(new BorderLayout());
		p.setBackground(bg);
		p.putClientProperty("chipKey", title);
		p.putClientProperty("FlatLaf.style", "arc:12;");

		JLabel ttl = new JLabel(title);
		ttl.setBorder(BorderFactory.createEmptyBorder(8, 8, 0, 8));
		ttl.setForeground(fg);

		JLabel num = new JLabel("0", SwingConstants.CENTER);
		num.setFont(num.getFont().deriveFont(Font.BOLD, 28f));
		num.setBorder(BorderFactory.createEmptyBorder(10, 10, 12, 10));
		num.setForeground(fg);
		num.putClientProperty("chipValue", title);

		p.add(ttl, BorderLayout.NORTH);
		p.add(num, BorderLayout.CENTER);
		p.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));

		return p;
	}

	private void updateChipCounts(JPanel chipRow, TodayStats s) {
		chipRow.setIgnoreRepaint(true);

		try {
			for (Component comp : chipRow.getComponents()) {
				if (!(comp instanceof JPanel))
					continue;
				JPanel p = (JPanel) comp;
				String key = (String) p.getClientProperty("chipKey");
				if (key == null)
					continue;

				int val;
				if ("Overdue".equals(key)) {
					val = s.overdue;
				} else if ("Due now".equals(key)) {
					val = s.dueNow;
				} else if ("Upcoming".equals(key)) {
					val = s.upcoming;
				} else if ("Taken".equals(key)) {
					val = s.taken;
				} else {
					val = 0;
				}

				for (Component child : p.getComponents()) {
					if (child instanceof JLabel) {
						JLabel lbl = (JLabel) child;
						if (key.equals(lbl.getClientProperty("chipValue"))) {
							lbl.setText(String.valueOf(val));
						}
					}
				}
			}
		} finally {
			chipRow.setIgnoreRepaint(false);
			SwingUtilities.invokeLater(() -> {
				chipRow.revalidate();
				chipRow.repaint();
			});
		}
	}

	// Helper methods to get current user info from AppState
	private Principal getCurrentUser() {
		return AppState.get().getCurrentUser();
	}

	private String getCurrentUserId() {
		Principal currentUser = getCurrentUser();
		return currentUser != null ? currentUser.getUserId() : null;
	}
}
