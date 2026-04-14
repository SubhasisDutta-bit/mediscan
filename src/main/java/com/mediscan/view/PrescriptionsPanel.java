package com.mediscan.view;

import java.awt.*;
import java.util.*;
import java.util.List;

import javax.swing.*;

import com.mediscan.AppState;
import com.mediscan.dao.*;
import com.mediscan.model.*;

public class PrescriptionsPanel extends JPanel {
    private static final long serialVersionUID = 1L;

    private final MemberDAO memberDao = new MemberDAO();
    private final PrescriptionDAO prescriptionDao = new PrescriptionDAO();
    private final PrescriptionMedicineDAO prescriptionMedicineDao = new PrescriptionMedicineDAO();

    private JComboBox<Member> memberComboBox;
    private JPanel cardsPanel;
    private JLabel infoLabel;

    public PrescriptionsPanel() {
        initialize();
    }

    private void initialize() {
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        setBackground(AppTheme.getPanelBackground());

        // Top panel with member selector and buttons
        JPanel topPanel = new JPanel(new BorderLayout());
        topPanel.setOpaque(false);

        JPanel leftPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        leftPanel.setOpaque(false);
        leftPanel.add(new JLabel("👤 Member:"));
        memberComboBox = new JComboBox<>();
        memberComboBox.setPreferredSize(new Dimension(250, memberComboBox.getPreferredSize().height));
        memberComboBox.putClientProperty("JComponent.roundRect", true);
        leftPanel.add(memberComboBox);
        topPanel.add(leftPanel, BorderLayout.WEST);

        // Buttons
        JPanel rightPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        rightPanel.setOpaque(false);

        JButton scanBtn = new JButton("📷 Scan Prescription");
        scanBtn.addActionListener(e -> openPrescriptionScanner());
        scanBtn.putClientProperty("JButton.buttonType", "roundRect");
        scanBtn.setBackground(AppTheme.PRIMARY);
        scanBtn.setForeground(Color.WHITE);
        rightPanel.add(scanBtn);

        JButton refreshBtn = new JButton("🔄 Refresh");
        refreshBtn.addActionListener(e -> updateContent());
        refreshBtn.putClientProperty("JButton.buttonType", "roundRect");
        rightPanel.add(refreshBtn);

        topPanel.add(rightPanel, BorderLayout.EAST);
        add(topPanel, BorderLayout.NORTH);

        // Main content (Cards)
        cardsPanel = new JPanel(new ModifiedFlowLayout(FlowLayout.LEFT, 15, 15));
        cardsPanel.setOpaque(false);

        JScrollPane scrollPane = new JScrollPane(cardsPanel);
        scrollPane.setBorder(null);
        scrollPane.getViewport().setOpaque(false);
        scrollPane.setOpaque(false);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        add(scrollPane, BorderLayout.CENTER);

        // Status footer
        infoLabel = new JLabel(" ");
        infoLabel.setForeground(AppTheme.getSecondaryTextColor());
        infoLabel.setBorder(BorderFactory.createEmptyBorder(10, 5, 0, 0));
        add(infoLabel, BorderLayout.SOUTH);

        // Load members
        loadMembers();

        // Initial load
        memberComboBox.addActionListener(e -> updateContent());

        // Listen to member update events
        EventBus.addListener(AppEvent.MEMBERS_UPDATED, e -> {
            SwingUtilities.invokeLater(() -> {
                Member currentSelection = (Member) memberComboBox.getSelectedItem();
                loadMembers();
                // Try to restore selection
                if (currentSelection != null && currentSelection.getId() != null) {
                    for (int i = 0; i < memberComboBox.getItemCount(); i++) {
                        Member m = memberComboBox.getItemAt(i);
                        if (m.getId() != null && m.getId().equals(currentSelection.getId())) {
                            memberComboBox.setSelectedIndex(i);
                            break;
                        }
                    }
                }
            });
        });

        updateContent();
    }

    private void loadMembers() {
        memberComboBox.removeAllItems();
        try {
            String userId = getCurrentUserId();
            List<Member> members = memberDao.listActiveMemByUserId(userId);

            Member selfMember = AppState.get().getCurrentUserSelfMember();
            if (selfMember != null) {
                boolean alreadyExists = members.stream().anyMatch(
                        m -> m.getId() != null && selfMember.getId() != null && m.getId().equals(selfMember.getId()));

                if (!alreadyExists) {
                    members.add(0, selfMember);
                }
            }

            for (Member m : members) {
                memberComboBox.addItem(m);
            }
        } catch (Exception e) {
            // Ignore error
        }
    }

    private void updateContent() {
        Member selectedMember = (Member) memberComboBox.getSelectedItem();
        if (selectedMember == null) {
            cardsPanel.removeAll();
            cardsPanel.revalidate();
            cardsPanel.repaint();
            infoLabel.setText("Please select a member.");
            return;
        }

        cardsPanel.removeAll();
        infoLabel.setText("Loading prescriptions...");
        cardsPanel.revalidate();
        cardsPanel.repaint();

        SwingWorker<Map<Prescription, Integer>, Void> worker = new SwingWorker<Map<Prescription, Integer>, Void>() {
            @Override
            protected Map<Prescription, Integer> doInBackground() throws Exception {
                if (isCancelled())
                    return new LinkedHashMap<>();
                List<Prescription> ps = prescriptionDao.listByMember(selectedMember.getId());
                Map<Prescription, Integer> map = new LinkedHashMap<>();
                for (Prescription p : ps) {
                    int count = prescriptionMedicineDao.listByPrescription(p.getId()).size();
                    map.put(p, count);
                }
                return map;
            }

            @Override
            protected void done() {
                if (isCancelled())
                    return;
                try {
                    Map<Prescription, Integer> map = get();
                    cardsPanel.removeAll();

                    if (map.isEmpty()) {
                        infoLabel.setText("No prescriptions found for " + selectedMember.getFullName());
                    } else {
                        infoLabel.setText("Showing " + map.size() + " prescriptions.");
                        for (Map.Entry<Prescription, Integer> entry : map.entrySet()) {
                            PrescriptionCard card = new PrescriptionCard(
                                entry.getKey(), entry.getValue(),
                                // View handler
                                p -> {
                                    PrescriptionDetailDialog dlg = new PrescriptionDetailDialog(
                                            (Window) SwingUtilities.getWindowAncestor(PrescriptionsPanel.this), p);
                                    dlg.setVisible(true);
                                },
                                // Delete handler
                                p -> deletePrescription(p),
                                // Edit (Re-scan) handler
                                p -> editPrescription(p)
                            );
                            card.setPreferredSize(new Dimension(300, 200));
                            cardsPanel.add(card);
                        }
                    }
                    cardsPanel.revalidate();
                    cardsPanel.repaint();
                } catch (Exception e) {
                    e.printStackTrace();
                    infoLabel.setText("Error loading prescriptions.");
                }
            }
        };
        worker.execute();
    }

    private String getCurrentUserId() {
        Principal currentUser = AppState.get().getCurrentUser();
        return currentUser != null ? currentUser.getUserId() : null;
    }

    public void reload() {
        loadMembers();
        updateContent();
    }

    private void openPrescriptionScanner() {
        try {
            if (getTopLevelAncestor() instanceof Window) {
                Member selectedMember = (Member) memberComboBox.getSelectedItem();
                Long memberId = selectedMember != null ? selectedMember.getId() : null;
                PrescriptionScanningDialog dialog = new PrescriptionScanningDialog((Window) getTopLevelAncestor(),
                        memberId);
                dialog.setVisible(true);
                if (dialog.getPrescription() != null) {
                    updateContent();
                }
            } else {
                JOptionPane.showMessageDialog(this, "Cannot open scanner dialog.", "Error", JOptionPane.ERROR_MESSAGE);
            }
        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void deletePrescription(Prescription p) {
        int confirm = JOptionPane.showConfirmDialog(this,
            "Are you sure you want to delete this prescription from Dr. " +
            (p.getDoctorName() != null ? p.getDoctorName() : "Unknown") + "?\n" +
            "All associated medications will also be removed.",
            "Delete Prescription", JOptionPane.YES_NO_OPTION,
            JOptionPane.WARNING_MESSAGE);
        if (confirm != JOptionPane.YES_OPTION) return;

        try {
            com.mediscan.dao.MedicationDAO mDao = new com.mediscan.dao.MedicationDAO();
            mDao.deleteByPrescriptionId(p.getId());
            com.mediscan.dao.HealthIssueDAO hiDao = new com.mediscan.dao.HealthIssueDAO();
            hiDao.deleteByPrescriptionId(p.getId());
            
            var meds = prescriptionMedicineDao.listByPrescription(p.getId());
            for (var med : meds) {
                prescriptionMedicineDao.delete(med.getId());
            }
            prescriptionDao.delete(p.getId());
            updateContent();
        } catch (Exception ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this,
                "Error deleting prescription: " + ex.getMessage(),
                "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void editPrescription(Prescription p) {
        try {
            Member selectedMember = (Member) memberComboBox.getSelectedItem();
            Long memberId = selectedMember != null ? selectedMember.getId() : null;
            if (getTopLevelAncestor() instanceof Window) {
                PrescriptionScanningDialog dialog = new PrescriptionScanningDialog(
                    (Window) getTopLevelAncestor(), memberId);
                dialog.setVisible(true);
                if (dialog.getPrescription() != null) {
                    // New prescription saved — delete the old one
                    try {
                        com.mediscan.dao.MedicationDAO mDao = new com.mediscan.dao.MedicationDAO();
                        mDao.deleteByPrescriptionId(p.getId());
                        com.mediscan.dao.HealthIssueDAO hiDao = new com.mediscan.dao.HealthIssueDAO();
                        hiDao.deleteByPrescriptionId(p.getId());
                        
                        var meds = prescriptionMedicineDao.listByPrescription(p.getId());
                        for (var med : meds) {
                            prescriptionMedicineDao.delete(med.getId());
                        }
                        prescriptionDao.delete(p.getId());
                    } catch (Exception ignored) {}
                    updateContent();
                }
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    static class ModifiedFlowLayout extends FlowLayout {
        public ModifiedFlowLayout() {
            super();
        }

        public ModifiedFlowLayout(int align) {
            super(align);
        }

        public ModifiedFlowLayout(int align, int hgap, int vgap) {
            super(align, hgap, vgap);
        }

        public Dimension minimumLayoutSize(Container target) {
            return computeSize(target, true);
        }

        public Dimension preferredLayoutSize(Container target) {
            return computeSize(target, false);
        }

        private Dimension computeSize(Container target, boolean minimum) {
            synchronized (target.getTreeLock()) {
                int hgap = getHgap();
                int vgap = getVgap();
                int w = target.getWidth();
                if (w == 0)
                    w = Integer.MAX_VALUE;

                Insets insets = target.getInsets();
                if (insets == null)
                    insets = new Insets(0, 0, 0, 0);
                int reqdWidth = 0;

                int maxwidth = w - (insets.left + insets.right + hgap * 2);
                int n = target.getComponentCount();
                int x = 0;
                int y = insets.top + vgap;
                int rowHeight = 0;

                for (int i = 0; i < n; i++) {
                    Component c = target.getComponent(i);
                    if (c.isVisible()) {
                        Dimension d = minimum ? c.getMinimumSize() : c.getPreferredSize();
                        if ((x == 0) || ((x + d.width) <= maxwidth)) {
                            if (x > 0)
                                x += hgap;
                            x += d.width;
                            rowHeight = Math.max(rowHeight, d.height);
                        } else {
                            x = d.width;
                            y += vgap + rowHeight;
                            rowHeight = d.height;
                        }
                        reqdWidth = Math.max(reqdWidth, x);
                    }
                }
                y += rowHeight + vgap + insets.bottom;
                return new Dimension(reqdWidth + insets.left + insets.right, y);
            }
        }
    }
}
