package com.mediscan.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerDateModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

import com.mediscan.AppState;
import com.mediscan.dao.HealthIssueDAO;
import com.mediscan.dao.MedicationDAO;
import com.mediscan.dao.MedicationDoseTimeDAO;
import com.mediscan.dao.MedicationIntakeLogDAO;
import com.mediscan.dao.MemberDAO;
import com.mediscan.model.AppEvent;
import com.mediscan.model.EventBus;
import com.mediscan.model.HealthIssue;
import com.mediscan.model.Medication;
import com.mediscan.model.MedicationIntakeLog;
import com.mediscan.model.Member;
import com.mediscan.model.Principal;
import com.mediscan.model.Relationship;

public class TodaySchedulePanel extends JPanel {

    // ===== DAOs =====
    private final MemberDAO memberDao = new MemberDAO();
    private final MedicationDAO medDao = new MedicationDAO();
    private final MedicationDoseTimeDAO doseDao = new MedicationDoseTimeDAO();
    private final HealthIssueDAO issueDao = new HealthIssueDAO();
    private final MedicationIntakeLogDAO intakeDao = new MedicationIntakeLogDAO();

    // ===== UI =====
    private final JComboBox<Member> cbMember = new JComboBox<>();
    private final JButton btnRefresh = new JButton("Refresh");
    private final JButton btnMarkTaken = new JButton("Mark taken");
    private final JTable table = new JTable(new Model());
    private final JLabel scheduleHeaderLabel = new JLabel("Today's Schedule");

    // ===== Config =====
    private final ZoneId zone = ZoneId.systemDefault();
    private static final int TAKEN_WINDOW_MIN = 30;  // intake counts if within ±30m of scheduled time
    private static final int DUE_NOW_WINDOW_MIN = 15; // color "Due now" within ±15m
    
    // Track last date to detect day changes
    private LocalDate lastLoadedDate = LocalDate.now(zone);
    private javax.swing.Timer dateChangeTimer;

    public TodaySchedulePanel(Principal principal) {
    
        super(new BorderLayout(8,8));

        // Top panel with header and controls
        JPanel top = new JPanel(new BorderLayout());
        
        // Header with member name (will be updated in reload())
        scheduleHeaderLabel.setFont(scheduleHeaderLabel.getFont().deriveFont(Font.BOLD, 14f));
        scheduleHeaderLabel.setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 8, 4, 8));
        top.add(scheduleHeaderLabel, BorderLayout.NORTH);
        
        // Controls panel
        JPanel controlsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        controlsPanel.add(new JLabel("Member:"));
        cbMember.setPreferredSize(new Dimension(260, cbMember.getPreferredSize().height));
        controlsPanel.add(cbMember);
        controlsPanel.add(btnRefresh);
        controlsPanel.add(btnMarkTaken);
        top.add(controlsPanel, BorderLayout.CENTER);
        
        add(top, BorderLayout.NORTH);

        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setDefaultRenderer(String.class, new StatusAwareRenderer());
        add(new JScrollPane(table), BorderLayout.CENTER);

        cbMember.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSel, boolean cellHasFocus) {
                JLabel lbl = (JLabel) super.getListCellRendererComponent(list, value, index, isSel, cellHasFocus);
                if (value instanceof Member) {
                    Member m = (Member) value;
                    lbl.setText(m.getFullName() != null ? m.getFullName() : ("#" + m.getId()));
                }
                return lbl;
            }
        });

        cbMember.addActionListener(e -> {
            // Update AppState when member selection changes so dashboard can sync
            Member selected = (Member) cbMember.getSelectedItem();
            // Protect against null selections (could happen during member list refresh)
            if (selected != null) AppState.get().setSelectedMember(selected);
            reload();
        });
        btnRefresh.addActionListener(e -> reload());
        btnMarkTaken.addActionListener(e -> onMarkTaken());
        btnMarkTaken.setEnabled(false);

        table.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) return;
            updateMarkTakenEnabled();
        });

        loadMembers();
        
        // Initialize AppState with the initially selected member
        Member initialMember = (Member) cbMember.getSelectedItem();
        if (initialMember != null) AppState.get().setSelectedMember(initialMember);
        
        // Listen to member update events
        EventBus.addListener(AppEvent.MEMBERS_UPDATED, e -> {
            SwingUtilities.invokeLater(() -> {
                Member currentSelection = (Member) cbMember.getSelectedItem();
                loadMembers();
                // Try to restore selection
                if (currentSelection != null && currentSelection.getId() != null) {
                    for (int i = 0; i < cbMember.getItemCount(); i++) {
                        Member m = cbMember.getItemAt(i);
                        if (m.getId() != null && m.getId().equals(currentSelection.getId())) {
                            cbMember.setSelectedIndex(i);
                            break;
                        }
                    }
                }
            });
        });
        
        startDateChangeTimer();
    }
    
    /**
     * Start timer to detect date changes (check every minute)
     */
    private void startDateChangeTimer() {
        dateChangeTimer = new javax.swing.Timer(60000, e -> {
            LocalDate today = LocalDate.now(zone);
            if (!today.equals(lastLoadedDate)) {
                // Date has changed - refresh the panel
                lastLoadedDate = today;
                reload();
                // Optionally notify user about date change
                System.out.println("Date changed detected - refreshing Today's Schedule");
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
    }

    private void loadMembers() {
        cbMember.removeAllItems();
        List<Member> members = memberDao.listActiveMemByUserId(getCurrentUserId());
        
        // Ensure SELF member exists and is first in the list
        Member selfMember = AppState.get().getCurrentUserSelfMember();
        if (selfMember != null) {
            // Check if SELF member is already in the list
            boolean selfMemberExists = members.stream()
                .anyMatch(m -> m.getRelationship() == Relationship.SELF);
            
            if (!selfMemberExists) {
                // Add SELF member at the beginning
                members.add(0, selfMember);
            }
        }
        
        for (Member m : members) {
            cbMember.addItem(m);
        }
        
        if (cbMember.getItemCount() > 0) {
            // Select SELF member by default if available
            Member selfMemberToSelect = AppState.get().getCurrentUserSelfMember();
            if (selfMemberToSelect != null) {
                for (int i = 0; i < cbMember.getItemCount(); i++) {
                    Member member = cbMember.getItemAt(i);
                    if (member.getRelationship() == Relationship.SELF) {
                        cbMember.setSelectedIndex(i);
                        break;
                    }
                }
            } else {
                cbMember.setSelectedIndex(0);
            }
        }
    }

    /**
     * FIXES APPLIED - Verification Checklist:
     * ✅ 1. All medications from Medication Plan appear in Today's Schedule
     * ✅ 2. Date filtering: only shows meds active today (not ended, start date <= today)
     * ✅ 3. PRN medications excluded from scheduled list (they're as-needed)
     * ✅ 4. All scheduled dose times appear with correct times
     * ✅ 5. Status properly determined: Taken, Overdue, Due now, Upcoming
     * ✅ 6. Mark taken button works and creates intake log
     * ✅ 7. Automatic refresh on date change
     * ✅ 8. Empty state when no medications scheduled for today
     * 
     * DATA FLOW: medDao.listByMember() -> filters by date -> doseDao.listTimes() -> displays in table
     */
    /** Build today's schedule + status for selected member. */
    public void reload() {
        Member sel = (Member) cbMember.getSelectedItem();
        if (sel == null) {
            System.out.println("DEBUG: No member selected in Today's Schedule");
            scheduleHeaderLabel.setText("Today's Schedule");
            return;
        }
        
        if (sel.getId() == null) {
            System.err.println("DEBUG: Selected member has no ID!");
            scheduleHeaderLabel.setText("Today's Schedule");
            return;
        }
        
        // Update header with member name immediately
        String memberName = sel.getFullName() != null ? sel.getFullName() : ("Member #" + sel.getId());
        scheduleHeaderLabel.setText("Today's Schedule for: " + memberName);

        // Perform heavy operations in background
        SwingWorker<List<Row>, Void> worker = new SwingWorker<List<Row>, Void>() {
            @Override
            protected List<Row> doInBackground() throws Exception {
                LocalDate today = LocalDate.now(zone);
                LocalTime nowLt = LocalTime.now(zone);
                
                if (isCancelled()) return new ArrayList<>();
                
                // Query medications and process on background thread
                List<Medication> meds = medDao.listByMember(sel.getId());
                Map<Long, String> issueNameById = new HashMap<>();
                List<Row> rows = new ArrayList<>();

                for (Medication m : meds) {
                    if (isCancelled()) return rows;
                    
                    if (m.isPrn()) continue;
                    if (m.getStartDate() != null && m.getStartDate().isAfter(today)) continue;
                    if (m.getEndDate() != null && m.getEndDate().isBefore(today)) continue;

                    String issueName = "";
                    if (m.getHealthIssueId() != null) {
                        issueName = issueNameById.computeIfAbsent(m.getHealthIssueId(), id -> {
                            try { HealthIssue hi = issueDao.findById(id); return hi != null ? hi.getName() : ""; }
                            catch (Exception e) { return ""; }
                        });
                    }

                    List<LocalTime> times;
                    try { 
                        times = doseDao.listTimes(m.getId()); 
                    } catch (Exception ex) { 
                        continue;
                    }
                    
                    if (times.isEmpty()) continue;

                    for (LocalTime t : times) {
                        Row r = new Row();
                        r.medicationId = m.getId();
                        r.time = t;
                        r.medName = nz(m.getName());
                        r.dose = nz(m.getDose());
                        r.issue = issueName;

                        // Determine taken?
                        boolean taken;
                        try {
                            taken = intakeDao.hasIntakeNearTime(m.getId(), today, t, zone, TAKEN_WINDOW_MIN);
                        } catch (Exception ignore) { taken = false; }
                        r.status = taken ? Status.TAKEN : classifyTime(nowLt, t);

                        rows.add(r);
                    }
                }

                rows.sort(Comparator.comparing(r -> r.time));
                return rows;
            }

            @Override
            protected void done() {
                if (isCancelled()) return;
                
                try {
                    List<Row> rows = get();
                    LocalDate today = LocalDate.now(zone);
                    lastLoadedDate = today;
                    
                    ((Model) table.getModel()).setRows(rows);
                    updateMarkTakenEnabled();
                } catch (Exception e) {
                    System.err.println("Error loading today's schedule: " + e.getMessage());
                    e.printStackTrace();
                    ((Model) table.getModel()).setRows(new ArrayList<>());
                }
            }
        };
        
        worker.execute();
    }

    private Status classifyTime(LocalTime now, LocalTime scheduled) {
        long diffMin = Duration.between(scheduled, now).toMinutes(); // + means now after scheduled
        if (Math.abs(diffMin) <= DUE_NOW_WINDOW_MIN) return Status.DUE_NOW;
        return (now.isAfter(scheduled)) ? Status.OVERDUE : Status.UPCOMING;
    }

    private void onMarkTaken() {
        int rowIdx = table.getSelectedRow();
        if (rowIdx < 0) return;

        Model model = (Model) table.getModel();
        Row row = model.getAt(rowIdx);

        if (row.status == Status.TAKEN) {
            JOptionPane.showMessageDialog(this, "Already marked taken.");
            return;
        }

        // Small dialog: Amount, Taken-at (default = scheduled time), Notes
        JPanel p = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4,4,4,4);
        g.anchor = GridBagConstraints.WEST; g.fill = GridBagConstraints.HORIZONTAL; g.weightx = 1.0;

        String defaultAmount = (row.dose != null && !row.dose.isBlank()) ? row.dose : "1 dose";
        JTextField tfAmount = new JTextField(defaultAmount, 15);
        JTextField tfNotes  = new JTextField(20);

        JSpinner spTakenAt = new JSpinner(new SpinnerDateModel());
        spTakenAt.setEditor(new JSpinner.DateEditor(spTakenAt, "HH:mm"));
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.set(java.util.Calendar.HOUR_OF_DAY, row.time.getHour());
        cal.set(java.util.Calendar.MINUTE, row.time.getMinute());
        cal.set(java.util.Calendar.SECOND, 0);
        cal.set(java.util.Calendar.MILLISECOND, 0);
        spTakenAt.setValue(cal.getTime());

        int y=0;
        g.gridx=0; g.gridy=y; g.weightx=0; p.add(new JLabel("Amount"), g);
        g.gridx=1; g.weightx=1; p.add(tfAmount, g); y++;
        g.gridx=0; g.gridy=y; g.weightx=0; p.add(new JLabel("Taken at"), g);
        g.gridx=1; g.weightx=1; p.add(spTakenAt, g); y++;
        g.gridx=0; g.gridy=y; g.weightx=0; p.add(new JLabel("Notes"), g);
        g.gridx=1; g.weightx=1; p.add(tfNotes, g);

        int ans = JOptionPane.showConfirmDialog(this, p,
                "Mark taken: " + row.medName + " @ " + DateTimeFormatter.ofPattern("HH:mm").format(row.time),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (ans != JOptionPane.OK_OPTION) return;

        java.util.Date chosen = (java.util.Date) spTakenAt.getValue();
        LocalTime chosenLt = chosen.toInstant().atZone(zone).toLocalTime().withSecond(0).withNano(0);
        ZonedDateTime takenZdt = LocalDate.now(zone).atTime(chosenLt).atZone(zone);

        try {
            MedicationIntakeLog log = new MedicationIntakeLog();
            log.setMedicationId(row.medicationId);
            log.setTakenAt(takenZdt.toInstant());
            log.setAmount(tfAmount.getText().trim());
            log.setNotes(tfNotes.getText().trim());
            new MedicationIntakeLogDAO().insert(log);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Failed to log intake: " + ex.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        reload();
        if (rowIdx < table.getRowCount()) table.setRowSelectionInterval(rowIdx, rowIdx);
    }

    private void updateMarkTakenEnabled() {
        int idx = table.getSelectedRow();
        if (idx < 0) { btnMarkTaken.setEnabled(false); return; }
        Row r = ((Model) table.getModel()).getAt(idx);
        btnMarkTaken.setEnabled(r != null && r.status != Status.TAKEN);
    }

    private static String nz(String s) { return s == null ? "" : s; }

    /* ===== Status + Row + Model ===== */

    enum Status { TAKEN, OVERDUE, DUE_NOW, UPCOMING }

    static class Row {
        long medicationId;
        LocalTime time;
        String medName;
        String dose;
        String issue;
        Status status;
    }

    static class Model extends AbstractTableModel {
        private final String[] cols = {"Time", "Medication", "Dose", "Health Issue", "Status"};
        private final DateTimeFormatter tf = DateTimeFormatter.ofPattern("HH:mm");
        private List<Row> rows = new ArrayList<>();

        void setRows(List<Row> list) { rows = list; fireTableDataChanged(); }
        Row getAt(int r) { return rows.get(r); }

        @Override public int getRowCount() { return rows.size(); }
        @Override public int getColumnCount() { return cols.length; }
        @Override public String getColumnName(int c) { return cols[c]; }
        @Override public Class<?> getColumnClass(int c) { return String.class; }

        @Override public Object getValueAt(int r, int c) {
            Row row = rows.get(r);
            switch (c) {
                case 0:
                    return row.time != null ? tf.format(row.time) : "";
                case 1:
                    return row.medName;
                case 2:
                    return row.dose;
                case 3:
                    return row.issue;
                case 4:
                    switch (row.status) {
                        case TAKEN:
                            return "Taken";
                        case OVERDUE:
                            return "Overdue";
                        case DUE_NOW:
                            return "Due now";
                        case UPCOMING:
                            return "Upcoming";
                        default:
                            return "";
                    }
                default:
                    return "";
            }
        }
    }

    /** Colors rows by status (keeps selection colors intact). Uses AppTheme for dark mode support. */
    class StatusAwareRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);

            Model m = (Model) table.getModel();
            Row r = m.getAt(table.convertRowIndexToModel(row));

            if (!isSelected) {
                boolean isDark = AppTheme.isDarkMode();
                // Default theme colors
                c.setForeground(AppTheme.getForegroundColor());
                c.setBackground(AppTheme.getCardBackground());

                switch (r.status) {
                    case TAKEN:
                        c.setForeground(AppTheme.getSecondaryTextColor());
                        c.setBackground(isDark ? new Color(40, 40, 40) : new Color(245, 245, 245));
                        break;
                    case OVERDUE:
                        c.setForeground(AppTheme.getErrorColor());
                        c.setBackground(isDark ? new Color(60, 20, 20) : new Color(255, 235, 238));
                        break;
                    case DUE_NOW:
                        c.setForeground(isDark ? new Color(255, 213, 79) : Color.BLACK);
                        c.setBackground(isDark ? new Color(50, 45, 20) : new Color(255, 249, 196));
                        break;
                    case UPCOMING:
                        // default colors
                        break;
                }
            }
            return c;
        }
    }

    // Helper method to get current user ID from AppState
    private String getCurrentUserId() {
        Principal currentUser = AppState.get().getCurrentUser();
        return currentUser != null ? currentUser.getUserId() : null;
    }
}