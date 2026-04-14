package com.mediscan.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.sql.SQLException;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

import com.formdev.flatlaf.FlatClientProperties;
import com.mediscan.AppState;
import com.mediscan.dao.BmiRecordDAO;
import com.mediscan.dao.MemberDAO;
import com.mediscan.model.AppEvent;
import com.mediscan.model.BmiRecord;
import com.mediscan.model.EventBus;
import com.mediscan.model.Member;
import com.mediscan.model.Principal;
import com.mediscan.model.Relationship;

/**
 * Redesigned BMI Tracking panel with card-based layout.
 * Single member selector at top, BMI summary card, trend chart, and records table.
 */
public class BmiPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    
    private final MemberDAO memberDao = new MemberDAO();
    private final BmiRecordDAO bmiDao = new BmiRecordDAO();
    
    private BmiTrendCard trendCard;
    private BmiRecordsTable recordsTable;
    private JComboBox<MemberItem> cbMember;
    private JButton btnAddRecord;
    private JButton btnEditRecord;
    
    // Summary card labels
    private JLabel lblCurrentBmi;
    private JLabel lblBmiCategory;
    private JLabel lblWeight;
    private JLabel lblHeight;
    private JLabel lblLastRecorded;
    
    public BmiPanel(Principal principal) {
        initComponents();
        loadMembers();
        refreshData();
    }
    
    private void initComponents() {
        setLayout(new BorderLayout(0, 0));
        setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        
        // ===== TOP: Header bar with member selector + action buttons =====
        JPanel headerBar = new JPanel(new BorderLayout());
        headerBar.setOpaque(false);
        headerBar.setBorder(BorderFactory.createEmptyBorder(0, 0, 12, 0));
        
        // Title
        JLabel titleLabel = new JLabel("📊 BMI Tracking");
        titleLabel.setFont(AppTheme.getHeaderFont());
        
        // Controls row
        JPanel controlsRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        controlsRow.setOpaque(false);
        
        JLabel memberLabel = new JLabel("Member:");
        memberLabel.setFont(AppTheme.getSubHeaderFont());
        controlsRow.add(memberLabel);
        
        cbMember = new JComboBox<>();
        cbMember.setPreferredSize(new Dimension(220, 32));
        cbMember.putClientProperty(FlatClientProperties.STYLE, "arc: 8;");
        controlsRow.add(cbMember);
        
        btnAddRecord = new JButton("➕ Add BMI Record");
        btnAddRecord.setBackground(AppTheme.PRIMARY);
        btnAddRecord.setForeground(Color.WHITE);
        btnAddRecord.setFont(AppTheme.getSubHeaderFont());
        btnAddRecord.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btnAddRecord.putClientProperty("JButton.buttonType", "roundRect");
        btnAddRecord.addActionListener(e -> showAddBmiDialog());
        controlsRow.add(btnAddRecord);
        
        btnEditRecord = new JButton("✏️ Edit Selected");
        btnEditRecord.setEnabled(false);
        btnEditRecord.setToolTipText("Select a record from the table to edit");
        btnEditRecord.putClientProperty("JButton.buttonType", "roundRect");
        btnEditRecord.addActionListener(e -> showEditBmiDialog());
        controlsRow.add(btnEditRecord);
        
        headerBar.add(titleLabel, BorderLayout.WEST);
        headerBar.add(controlsRow, BorderLayout.EAST);
        add(headerBar, BorderLayout.NORTH);
        
        // ===== CENTER: Summary card + Trend chart + Records table =====
        JPanel centerContent = new JPanel();
        centerContent.setLayout(new BoxLayout(centerContent, BoxLayout.Y_AXIS));
        centerContent.setOpaque(false);
        
        // BMI Summary Card (shows latest BMI at a glance)
        JPanel summaryCard = buildSummaryCard();
        summaryCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 100));
        centerContent.add(summaryCard);
        centerContent.add(Box.createVerticalStrut(12));
        
        // BMI Trend Chart — uses external member control (no duplicate combo)
        trendCard = new BmiTrendCard(getCurrentUserId());
        trendCard.setPreferredSize(new Dimension(800, 320));
        trendCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 400));
        centerContent.add(trendCard);
        centerContent.add(Box.createVerticalStrut(12));
        
        // BMI Records Table
        recordsTable = new BmiRecordsTable();
        recordsTable.setPreferredSize(new Dimension(800, 250));
        recordsTable.setMaximumSize(new Dimension(Integer.MAX_VALUE, 400));
        recordsTable.setSelectionChangeListener(this::updateEditButtonState);
        centerContent.add(recordsTable);
        
        // Scrollable wrapper
        JScrollPane scrollPane = new JScrollPane(centerContent);
        scrollPane.setBorder(null);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        add(scrollPane, BorderLayout.CENTER);
        
        // Event handlers
        cbMember.addActionListener(e -> refreshData());
        
        // Listen to member update events
        EventBus.addListener(AppEvent.MEMBERS_UPDATED, e -> {
            SwingUtilities.invokeLater(() -> {
                MemberItem currentSelection = (MemberItem) cbMember.getSelectedItem();
                loadMembers();
                if (currentSelection != null && currentSelection.memberId != null) {
                    for (int i = 0; i < cbMember.getItemCount(); i++) {
                        MemberItem item = cbMember.getItemAt(i);
                        if (item.memberId != null && item.memberId.equals(currentSelection.memberId)) {
                            cbMember.setSelectedIndex(i);
                            break;
                        }
                    }
                }
            });
        });
        
        // Listen to BMI record events for auto-refresh
        EventBus.addListener(AppEvent.BMI_RECORD_ADDED, e -> SwingUtilities.invokeLater(this::refreshAfterChange));
        EventBus.addListener(AppEvent.BMI_RECORD_UPDATED, e -> SwingUtilities.invokeLater(this::refreshAfterChange));
    }
    
    /**
     * Build the BMI summary card showing latest BMI value at a glance.
     */
    private JPanel buildSummaryCard() {
        JPanel card = new JPanel(new GridBagLayout());
        card.putClientProperty(FlatClientProperties.STYLE, "arc: 16;");
        card.setBackground(AppTheme.getCardBackground());
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(AppTheme.getBorderColor()),
            BorderFactory.createEmptyBorder(12, 20, 12, 20)
        ));
        
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(2, 16, 2, 16);
        c.anchor = GridBagConstraints.WEST;
        
        // Current BMI (large, prominent)
        lblCurrentBmi = new JLabel("--");
        lblCurrentBmi.setFont(AppTheme.getTitleFont().deriveFont(Font.BOLD, 36f));
        c.gridx = 0; c.gridy = 0; c.gridheight = 2;
        card.add(lblCurrentBmi, c);
        
        // Category label
        lblBmiCategory = new JLabel("No data");
        lblBmiCategory.setFont(AppTheme.getSubHeaderFont());
        c.gridx = 1; c.gridy = 0; c.gridheight = 1;
        card.add(lblBmiCategory, c);
        
        // Weight & Height on second row
        lblWeight = new JLabel("Weight: --");
        lblWeight.setFont(AppTheme.getStandardFont());
        lblWeight.setForeground(AppTheme.getSecondaryTextColor());
        c.gridx = 1; c.gridy = 1;
        card.add(lblWeight, c);
        
        lblHeight = new JLabel("Height: --");
        lblHeight.setFont(AppTheme.getStandardFont());
        lblHeight.setForeground(AppTheme.getSecondaryTextColor());
        c.gridx = 2; c.gridy = 1;
        card.add(lblHeight, c);
        
        // Last recorded date
        lblLastRecorded = new JLabel("Last recorded: --");
        lblLastRecorded.setFont(AppTheme.getStandardFont());
        lblLastRecorded.setForeground(AppTheme.getSecondaryTextColor());
        c.gridx = 2; c.gridy = 0;
        card.add(lblLastRecorded, c);
        
        // Spacer to push everything left
        c.gridx = 3; c.gridy = 0; c.weightx = 1.0;
        card.add(new JLabel(), c);
        
        return card;
    }
    
    /**
     * Update the summary card with latest BMI data for selected member.
     */
    private void updateSummaryCard(Long memberId) {
        if (memberId == null) {
            lblCurrentBmi.setText("--");
            lblBmiCategory.setText("No member selected");
            lblBmiCategory.setForeground(AppTheme.getSecondaryTextColor());
            lblWeight.setText("Weight: --");
            lblHeight.setText("Height: --");
            lblLastRecorded.setText("Last recorded: --");
            return;
        }
        
        try {
            List<BmiRecord> records = bmiDao.listByMember(memberId);
            if (records == null || records.isEmpty()) {
                lblCurrentBmi.setText("--");
                lblBmiCategory.setText("No records yet");
                lblBmiCategory.setForeground(AppTheme.getSecondaryTextColor());
                lblWeight.setText("Weight: --");
                lblHeight.setText("Height: --");
                lblLastRecorded.setText("Last recorded: --");
                return;
            }
            
            // Get most recent record (sort by date descending)
            records.sort((a, b) -> {
                if (a.getRecordedAt() == null && b.getRecordedAt() == null) return 0;
                if (a.getRecordedAt() == null) return 1;
                if (b.getRecordedAt() == null) return -1;
                return b.getRecordedAt().compareTo(a.getRecordedAt());
            });
            
            BmiRecord latest = records.get(0);
            
            // BMI value
            if (latest.getBmi() != null) {
                lblCurrentBmi.setText(String.format("%.1f", latest.getBmi()));
            } else {
                lblCurrentBmi.setText("--");
            }
            
            // Category with color
            String category = latest.getBmiCategory();
            lblBmiCategory.setText(category != null ? category : "Unknown");
            if (latest.getBmi() != null) {
                double bmi = latest.getBmi();
                if (bmi < 18.5) {
                    lblBmiCategory.setForeground(AppTheme.INFO);
                } else if (bmi < 25) {
                    lblBmiCategory.setForeground(AppTheme.SUCCESS);
                } else if (bmi < 30) {
                    lblBmiCategory.setForeground(AppTheme.WARNING);
                } else {
                    lblBmiCategory.setForeground(AppTheme.DANGER);
                }
                lblCurrentBmi.setForeground(lblBmiCategory.getForeground());
            }
            
            // Weight & Height
            lblWeight.setText(latest.getWeight() != null ? String.format("Weight: %.1f kg", latest.getWeight()) : "Weight: --");
            lblHeight.setText(latest.getHeight() != null ? String.format("Height: %.1f cm", latest.getHeight()) : "Height: --");
            
            // Last recorded date
            if (latest.getRecordedAt() != null) {
                java.time.LocalDate date = latest.getRecordedAt().atZone(java.time.ZoneId.systemDefault()).toLocalDate();
                lblLastRecorded.setText("Last recorded: " + date.toString());
            } else {
                lblLastRecorded.setText("Last recorded: --");
            }
            
        } catch (Exception e) {
            lblCurrentBmi.setText("--");
            lblBmiCategory.setText("Error loading data");
            lblBmiCategory.setForeground(AppTheme.DANGER);
        }
    }
    
    private void loadMembers() {
        cbMember.removeAllItems();
        
        List<Member> list;
        try {
            list = memberDao.listActiveMemByUserId(getCurrentUserId());
        } catch (Exception ex) {
            list = List.of();
        }

        // Deduplicate members by id
        java.util.LinkedHashMap<Long, Member> unique = new java.util.LinkedHashMap<>();
        for (Member m : list) {
            if (m == null) continue;
            Long id = m.getId();
            if (id == null) {
                long key = -((long) (m.getFullName() != null ? m.getFullName().hashCode() : m.hashCode()));
                if (!unique.containsKey(key)) unique.put(key, m);
            } else {
                if (!unique.containsKey(id)) unique.put(id, m);
            }
        }

        // Ensure SELF member exists and is first
        Member selfMember = AppState.get().getCurrentUserSelfMember();
        if (selfMember != null) {
            try {
                if (selfMember.getId() == null || selfMember.getId() <= 0) {
                    long newId = memberDao.insert(selfMember);
                    if (newId > 0) selfMember.setId(newId);
                }
            } catch (Exception e) {
                // Ignore
            }
            java.util.List<Long> toRemove = new java.util.ArrayList<>();
            for (java.util.Map.Entry<Long, Member> en : unique.entrySet()) {
                Member m = en.getValue();
                if (m != null && m.getRelationship() == Relationship.SELF) toRemove.add(en.getKey());
            }
            for (Long k : toRemove) unique.remove(k);
        }

        for (Member m : unique.values()) {
            String name = (m.getFullName() != null && !m.getFullName().isBlank()) 
                ? m.getFullName() : ("Member #" + m.getId());
            cbMember.addItem(MemberItem.of(m.getId(), name));
        }

        // Prepend SELF member
        if (selfMember != null) {
            String selfName = (selfMember.getFullName() != null && !selfMember.getFullName().isBlank()) 
                ? selfMember.getFullName() : ("Member #" + selfMember.getId());
            javax.swing.DefaultComboBoxModel<MemberItem> model = new javax.swing.DefaultComboBoxModel<>();
            model.addElement(MemberItem.of(selfMember.getId(), selfName));
            for (int i = 0; i < cbMember.getItemCount(); i++) model.addElement(cbMember.getItemAt(i));
            cbMember.setModel(model);
        }
        
        if (cbMember.getItemCount() > 0) {
            cbMember.setSelectedIndex(0);
        }
        
        cbMember.setRenderer(new DefaultListCellRenderer() {
            @Override
            public java.awt.Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSel,
                    boolean cellHasFocus) {
                JLabel lbl = (JLabel) super.getListCellRendererComponent(list, value, index, isSel, cellHasFocus);
                if (value instanceof MemberItem mi) {
                    lbl.setText(mi.label);
                }
                return lbl;
            }
        });
    }
    
    private void showAddBmiDialog() {
        MemberItem selected = (MemberItem) cbMember.getSelectedItem();
        if (selected == null || selected.memberId == null) {
            if (cbMember.getItemCount() > 0) {
                cbMember.setSelectedIndex(0);
                selected = (MemberItem) cbMember.getSelectedItem();
            }
            if (selected == null || selected.memberId == null) {
                javax.swing.JOptionPane.showMessageDialog(this,
                    "Please select a member to add BMI record.",
                    "No Member Selected",
                    javax.swing.JOptionPane.WARNING_MESSAGE);
                return;
            }
        }
        
        BmiRecordDialog dialog = new BmiRecordDialog(this, selected.memberId, null) {
            @Override
            public void dispose() {
                super.dispose();
                refreshAfterChange();
            }
        };
        dialog.setVisible(true);
    }
    
    private void showEditBmiDialog() {
        BmiRecord selectedRecord = recordsTable.getSelectedRecord();
        if (selectedRecord == null) {
            javax.swing.JOptionPane.showMessageDialog(this,
                "Please select one record to edit.",
                "No Record Selected",
                javax.swing.JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        BmiRecordDialog dialog = new BmiRecordDialog(this, selectedRecord.getMemberId(), selectedRecord) {
            @Override
            public void dispose() {
                super.dispose();
                refreshAfterChange();
            }
        };
        dialog.setVisible(true);
    }
    
    private void refreshAfterChange() {
        if (trendCard != null) {
            MemberItem sel = (MemberItem) cbMember.getSelectedItem();
            if (sel != null && sel.memberId != null) {
                trendCard.setMemberId(sel.memberId);
            }
        }
        if (recordsTable != null) {
            MemberItem sel = (MemberItem) cbMember.getSelectedItem();
            if (sel != null && sel.memberId != null) {
                recordsTable.loadRecords(sel.memberId, 0);
            }
        }
        MemberItem sel = (MemberItem) cbMember.getSelectedItem();
        updateSummaryCard(sel != null ? sel.memberId : null);
    }
    
    private void updateEditButtonState() {
        int selectedCount = recordsTable.getSelectedRowCount();
        btnEditRecord.setEnabled(selectedCount == 1);
        if (selectedCount != 1) {
            btnEditRecord.setToolTipText("Select a record from the table to edit");
        } else {
            btnEditRecord.setToolTipText(null);
        }
    }
    
    public void reload() {
        loadMembers();
        refreshData();
    }
    
    private void refreshData() {
        MemberItem selected = (MemberItem) cbMember.getSelectedItem();
        
        SwingWorker<Void, Void> worker = new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                if (isCancelled()) return null;
                
                // Reload trend card with selected member
                if (trendCard != null && selected != null && selected.memberId != null) {
                    trendCard.setMemberId(selected.memberId);
                }
                
                return null;
            }

            @Override
            protected void done() {
                if (isCancelled()) return;
                
                try {
                    // Update records table on EDT
                    if (recordsTable != null) {
                        if (selected != null && selected.memberId != null) {
                            recordsTable.loadRecords(selected.memberId, 0);
                        } else {
                            recordsTable.loadRecords(null, 0);
                        }
                        updateEditButtonState();
                    }
                    
                    // Update summary card
                    updateSummaryCard(selected != null ? selected.memberId : null);
                    
                } catch (Exception e) {
                    System.err.println("Error refreshing BMI data: " + e.getMessage());
                }
            }
        };
        
        worker.execute();
    }
    
    // Member combo item
    private static class MemberItem {
        final Long memberId;
        final String label;

        static MemberItem of(Long id, String label) {
            return new MemberItem(id, label);
        }

        private MemberItem(Long id, String label) {
            this.memberId = id;
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private String getCurrentUserId() {
        Principal currentUser = AppState.get().getCurrentUser();
        return currentUser != null ? currentUser.getUserId() : null;
    }
}
