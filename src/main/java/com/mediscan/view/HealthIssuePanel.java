package com.mediscan.view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import javax.swing.*;
import javax.swing.table.AbstractTableModel;

import com.formdev.flatlaf.FlatClientProperties;
import com.mediscan.AppState;
import com.mediscan.dao.HealthIssueDAO;
import com.mediscan.dao.MemberDAO;
import com.mediscan.model.AppEvent;
import com.mediscan.model.EventBus;
import com.mediscan.model.HealthIssue;
import com.mediscan.model.Member;
import com.mediscan.model.Principal;
import com.mediscan.model.Relationship;

public class HealthIssuePanel extends JPanel {

    private static final long serialVersionUID = 2597127198969773125L;
    private final MemberDAO memberDao = new MemberDAO();
    private final HealthIssueDAO issueDao = new HealthIssueDAO();

    private final JComboBox<Member> cbMember = new JComboBox<>();
    private final JTable table = new JTable(new Model());
    private final JButton btnAdd = new JButton("Add Issue");
    private final JButton btnEdit = new JButton("Edit Selected");

    public HealthIssuePanel(Principal prinicpal) {
        super(new BorderLayout(8, 8));
        setBackground(AppTheme.getPanelBackground());
        setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 10));
        top.setOpaque(false);
        top.add(new JLabel("👤 Member:"));
        cbMember.setPreferredSize(new Dimension(260, cbMember.getPreferredSize().height));
        cbMember.putClientProperty("JComponent.roundRect", true);
        top.add(cbMember);
        
        btnAdd.putClientProperty("JButton.buttonType", "roundRect");
        btnAdd.setBackground(AppTheme.PRIMARY);
        btnAdd.setForeground(java.awt.Color.WHITE);
        top.add(btnAdd);
        
        btnEdit.putClientProperty("JButton.buttonType", "roundRect");
        top.add(btnEdit);
        
        add(top, BorderLayout.NORTH);

        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setRowHeight(30);
        table.putClientProperty(FlatClientProperties.STYLE, "showHorizontalLines: true; showVerticalLines: false;");
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(AppTheme.getCardBackground());
        
        JPanel tableCard = new JPanel(new BorderLayout());
        tableCard.setBackground(AppTheme.getCardBackground());
        tableCard.putClientProperty(FlatClientProperties.STYLE, "arc: 16;");
        tableCard.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(AppTheme.getBorderColor()),
            BorderFactory.createEmptyBorder(5, 5, 5, 5)
        ));
        tableCard.add(scroll, BorderLayout.CENTER);
        
        add(tableCard, BorderLayout.CENTER);

        cbMember.addActionListener(e -> reload());
        btnAdd.addActionListener(e -> onAdd());
        btnEdit.addActionListener(e -> onEdit());

        loadMembers();

        EventBus.addListener(AppEvent.MEMBERS_UPDATED, e -> {
            SwingUtilities.invokeLater(() -> {
                Member currentSelection = (Member) cbMember.getSelectedItem();
                loadMembers();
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
        
        Member selfMember = AppState.get().getCurrentUserSelfMember();
        if (selfMember != null) {
            boolean selfMemberExists = members.stream()
                .anyMatch(m -> m.getRelationship() == Relationship.SELF);
            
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
        if (sel == null) return;

        SwingWorker<List<HealthIssue>, Void> worker = new SwingWorker<List<HealthIssue>, Void>() {
            @Override
            protected List<HealthIssue> doInBackground() throws Exception {
                if (isCancelled()) return new ArrayList<>();
                return issueDao.listByMember(sel.getId());
            }

            @Override
            protected void done() {
                if (isCancelled()) return;
                try {
                    List<HealthIssue> rows = get();
                    ((Model) table.getModel()).setRows(rows);
                } catch (Exception e) {
                    System.err.println("Error loading health issues: " + e.getMessage());
                    e.printStackTrace();
                    ((Model) table.getModel()).setRows(new ArrayList<>());
                }
            }
        };
        worker.execute();
    }

    private void onAdd() {
        Member sel = (Member) cbMember.getSelectedItem();
        if (sel == null) {
            JOptionPane.showMessageDialog(this, "Choose a member first.");
            return;
        }
        AddEditHealthIssueDialog dlg = new AddEditHealthIssueDialog(SwingUtilities.getWindowAncestor(this), null, sel.getId());
        dlg.setVisible(true);
        if (dlg.getResult() == AddEditHealthIssueDialog.Result.SAVED) reload();
    }

    private void onEdit() {
        int row = table.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Select a row to edit.");
            return;
        }
        HealthIssue hi = ((Model) table.getModel()).getAt(row);
        AddEditHealthIssueDialog dlg = new AddEditHealthIssueDialog(SwingUtilities.getWindowAncestor(this), hi, hi.getMemberId());
        dlg.setVisible(true);
        if (dlg.getResult() == AddEditHealthIssueDialog.Result.SAVED) reload();
    }

    static class Model extends AbstractTableModel {
        private final String[] cols = { "Name", "Status", "Severity", "Duration (Days)", "Occurred", "Resolved" };
        private final DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
        private final ZoneId zone = ZoneId.systemDefault();
        private List<HealthIssue> rows = new ArrayList<>();

        void setRows(List<HealthIssue> list) {
            rows = list;
            fireTableDataChanged();
        }

        HealthIssue getAt(int r) { return rows.get(r); }

        @Override public int getRowCount() { return rows.size(); }
        @Override public int getColumnCount() { return cols.length; }
        @Override public String getColumnName(int c) { return cols[c]; }

        @Override
        public Object getValueAt(int r, int c) {
            HealthIssue hi = rows.get(r);
            return switch (c) {
                case 0 -> hi.getName();
                case 1 -> hi.getStatus() != null ? hi.getStatus() : "-";
                case 2 -> hi.getSeverity() != null ? hi.getSeverity() : "-";
                case 3 -> hi.getDurationDays() != null ? hi.getDurationDays() : "-";
                case 4 -> hi.getOccurredAt() != null ? hi.getOccurredAt().atZone(zone).format(fmt) : "";
                case 5 -> hi.getResolvedAt() != null ? hi.getResolvedAt().atZone(zone).format(fmt) : "";
                default -> "";
            };
        }
    }

    private String getCurrentUserId() {
        Principal currentUser = AppState.get().getCurrentUser();
        return currentUser != null ? currentUser.getUserId() : null;
    }
}
