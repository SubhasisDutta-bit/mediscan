package com.mediscan.view;

import com.mediscan.AppState;
import com.mediscan.dao.HealthIssueDAO;
import com.mediscan.dao.MemberDAO;
import com.mediscan.dao.MedicationDAO;
import com.mediscan.dao.MedicationDoseTimeDAO;
import com.mediscan.model.AppEvent;
import com.mediscan.model.EventBus;
import com.mediscan.model.HealthIssue;
import com.mediscan.model.Member;
import com.mediscan.model.Principal;
import com.mediscan.model.Relationship;
import com.mediscan.model.Medication;
import com.mediscan.util.MedicationCostUtil;

import javax.swing.*;
import java.awt.*;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;

public class MedicationPanel extends JPanel {

    // DAOs
    private final MemberDAO memberDao = new MemberDAO();
    private final MedicationDAO medDao = new MedicationDAO();
    private final MedicationDoseTimeDAO doseDao = new MedicationDoseTimeDAO();
    private final HealthIssueDAO issueDao = new HealthIssueDAO();
    private final MedicationCostUtil costUtil = new MedicationCostUtil();

    // UI
    private final JComboBox<Member> cbMember = new JComboBox<>();
    private final JButton btnAdd = new JButton("Add Medication");
    private final JPanel cardsPanel = new JPanel();
    private final JScrollPane scrollPane;

    // Background Loading
    private SwingWorker<Void, Void> currentLoader;

    public MedicationPanel(Principal principal) {
        super(new BorderLayout(8, 8));

        // Top bar
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        top.setOpaque(false);
        top.add(new JLabel("Member:"));
        cbMember.setPreferredSize(new Dimension(260, cbMember.getPreferredSize().height));
        cbMember.putClientProperty("JComponent.roundRect", true);
        top.add(cbMember);

        btnAdd.putClientProperty("JButton.buttonType", "roundRect");
        btnAdd.setBackground(AppTheme.PRIMARY);
        btnAdd.setForeground(Color.WHITE);
        top.add(btnAdd);
        add(top, BorderLayout.NORTH);

        // Cards layout
        cardsPanel.setLayout(new ModifiedFlowLayout(FlowLayout.LEFT, 15, 15));
        cardsPanel.setBackground(AppTheme.getPanelBackground());

        scrollPane = new JScrollPane(cardsPanel);
        scrollPane.setBorder(null);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        add(scrollPane, BorderLayout.CENTER);

        // Render member names nicely
        cbMember.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected,
                    boolean cellHasFocus) {
                JLabel lbl = (JLabel) super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value instanceof Member) {
                    Member m = (Member) value;
                    lbl.setText(m.getFullName() != null ? m.getFullName() : ("#" + m.getId()));
                }
                return lbl;
            }
        });

        // Events
        cbMember.addActionListener(e -> reload());
        btnAdd.addActionListener(e -> onAdd());

        // Load initial data
        loadMembers();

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
    }

    private void loadMembers() {
        cbMember.removeAllItems();
        List<Member> members = memberDao.listActiveMemByUserId(getCurrentUserId());

        // Ensure SELF member exists and is first in the list
        Member selfMember = AppState.get().getCurrentUserSelfMember();
        if (selfMember != null) {
            boolean selfMemberExists = members.stream().anyMatch(m -> m.getRelationship() == Relationship.SELF);

            if (!selfMemberExists) {
                members.add(0, selfMember);
            }
        }

        for (Member m : members) {
            cbMember.addItem(m);
        }

        if (cbMember.getItemCount() > 0) {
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

    public void reload() {
        Member sel = (Member) cbMember.getSelectedItem();
        if (sel == null)
            return;

        if (currentLoader != null && !currentLoader.isDone()) {
            currentLoader.cancel(true);
        }

        cardsPanel.removeAll();
        JLabel loadingLbl = new JLabel("Loading medications...");
        loadingLbl.setForeground(AppTheme.getSecondaryTextColor());
        cardsPanel.add(loadingLbl);
        cardsPanel.revalidate();
        cardsPanel.repaint();

        currentLoader = new SwingWorker<Void, Void>() {
            private List<Medication> meds;
            private final Map<Long, String> issueCache = new HashMap<>();
            private final Map<Long, String> timesCache = new HashMap<>();
            private final Map<Long, String> costCache = new HashMap<>();

            @Override
            protected Void doInBackground() throws Exception {
                if (isCancelled())
                    return null;
                meds = medDao.listByMember(sel.getId());
                if (isCancelled())
                    return null;

                for (Medication m : meds) {
                    // Issue
                    String issueName = "";
                    if (m.getHealthIssueId() != null) {
                        try {
                            HealthIssue hi = issueDao.findById(m.getHealthIssueId());
                            if (hi != null && hi.getName() != null)
                                issueName = hi.getName();
                        } catch (Exception ignore) {
                        }
                    }
                    issueCache.put(m.getId(), issueName);

                    // Times
                    int doseTimesCount = 1;
                    try {
                        List<LocalTime> times = doseDao.listTimes(m.getId());
                        timesCache.put(m.getId(), timesToString(times));
                        if (!times.isEmpty())
                            doseTimesCount = times.size();
                    } catch (Exception ignore) {
                        timesCache.put(m.getId(), "");
                    }

                    // Cost
                    Double monthlyCost = costUtil.calculateMonthlyCost(m, doseTimesCount);
                    costCache.put(m.getId(), monthlyCost != null ? costUtil.formatCost(monthlyCost) : "");
                }
                return null;
            }

            @Override
            protected void done() {
                if (isCancelled())
                    return;
                try {
                    cardsPanel.removeAll();
                    if (meds == null || meds.isEmpty()) {
                        cardsPanel.setLayout(new GridBagLayout());
                        cardsPanel.add(new EmptyStatePanel("medication", "No medications found",
                                "Add a new medication for this member."));
                    } else {
                        // Reset layout for cards
                        cardsPanel.setLayout(new ModifiedFlowLayout(FlowLayout.LEFT, 15, 15));
                        for (Medication m : meds) {
                            String issueName = issueCache.get(m.getId());
                            String timesSummary = timesCache.get(m.getId());
                            String costStr = costCache.get(m.getId());

                            MedicationCard card = new MedicationCard(m, issueName, timesSummary, costStr,
                                    med -> openEditDialog(med));
                            card.setPreferredSize(new Dimension(380, 200));
                            cardsPanel.add(card);
                        }
                    }
                    cardsPanel.revalidate();
                    cardsPanel.repaint();
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        };
        currentLoader.execute();
    }

    private void onAdd() {
        Member sel = (Member) cbMember.getSelectedItem();
        if (sel == null) {
            JOptionPane.showMessageDialog(this, "Choose a member first.");
            return;
        }
        AddEditMedicationDialog dlg = new AddEditMedicationDialog(SwingUtilities.getWindowAncestor(this), null,
                sel.getId());
        dlg.setVisible(true);
        if (dlg.getResult() == AddEditMedicationDialog.Result.SAVED)
            reload();
    }

    private void openEditDialog(Medication m) {
        AddEditMedicationDialog dlg = new AddEditMedicationDialog(SwingUtilities.getWindowAncestor(this), m,
                m.getMemberId());
        dlg.setVisible(true);
        if (dlg.getResult() == AddEditMedicationDialog.Result.SAVED)
            reload();
    }

    private static String timesToString(List<LocalTime> times) {
        if (times == null || times.isEmpty())
            return "";
        return times.stream().sorted().map(t -> t.toString().substring(0, 5)).collect(Collectors.joining(", "));
    }

    private String getCurrentUserId() {
        Principal currentUser = AppState.get().getCurrentUser();
        return currentUser != null ? currentUser.getUserId() : null;
    }

    // Helper layout manager that correctly computes preferred size height based on
    // width
    private static class ModifiedFlowLayout extends FlowLayout {
        public ModifiedFlowLayout(int align, int hgap, int vgap) {
            super(align, hgap, vgap);
        }

        @Override
        public Dimension preferredLayoutSize(Container target) {
            return layoutSize(target, true);
        }

        @Override
        public Dimension minimumLayoutSize(Container target) {
            // Minimum size ignores contents but allows it to shrink
            Dimension min = super.minimumLayoutSize(target);
            min.width = 100;
            return min;
        }

        private Dimension layoutSize(Container target, boolean preferred) {
            synchronized (target.getTreeLock()) {
                int targetWidth = target.getSize().width;
                if (targetWidth == 0)
                    targetWidth = Integer.MAX_VALUE;

                int hgap = getHgap();
                int vgap = getVgap();
                Insets insets = target.getInsets();
                int horizontalInsetsAndGap = insets.left + insets.right + (hgap * 2);
                int maxWidth = targetWidth - horizontalInsetsAndGap;

                int reqWidth = 0;
                int reqHeight = insets.top + insets.bottom + vgap * 2;
                int rowWidth = 0;
                int rowHeight = 0;

                for (int i = 0, n = target.getComponentCount(); i < n; i++) {
                    Component c = target.getComponent(i);
                    if (c.isVisible()) {
                        Dimension d = preferred ? c.getPreferredSize() : c.getMinimumSize();
                        if (rowWidth + d.width > maxWidth && rowWidth > 0) {
                            reqWidth = Math.max(reqWidth, rowWidth);
                            reqHeight += rowHeight + vgap;
                            rowWidth = d.width;
                            rowHeight = d.height;
                        } else {
                            if (rowWidth > 0)
                                rowWidth += hgap;
                            rowWidth += d.width;
                            rowHeight = Math.max(rowHeight, d.height);
                        }
                    }
                }
                reqWidth = Math.max(reqWidth, rowWidth);
                reqHeight += rowHeight;
                return new Dimension(reqWidth + horizontalInsetsAndGap, reqHeight);
            }
        }
    }
}
