package com.mediscan.view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.AbstractTableModel;

import com.mediscan.dao.BmiRecordDAO;
import com.mediscan.model.BmiRecord;

/**
 * Table component showing all BMI records with date, value, weight, and height
 */
public class BmiRecordsTable extends JPanel {
    private static final long serialVersionUID = 1L;
    
    private final JTable table;
    private final BmiRecordsTableModel tableModel;
    private Runnable selectionChangeListener; // Callback for selection changes
    
    public BmiRecordsTable() {
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createTitledBorder("BMI Records History"));
        
        tableModel = new BmiRecordsTableModel();
        table = new JTable(tableModel);
        table.setRowHeight(28); // Increased for better readability
        table.setFillsViewportHeight(true);
        table.setAutoCreateRowSorter(true);
        table.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        
        // Set column widths
        table.getColumnModel().getColumn(0).setPreferredWidth(100); // Date
        table.getColumnModel().getColumn(1).setPreferredWidth(60);  // BMI
        table.getColumnModel().getColumn(2).setPreferredWidth(100);  // Category
        table.getColumnModel().getColumn(3).setPreferredWidth(90);   // Weight
        table.getColumnModel().getColumn(4).setPreferredWidth(90);   // Height
        table.getColumnModel().getColumn(5).setPreferredWidth(200);  // Notes
        
        // Listen for selection changes
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && selectionChangeListener != null) {
                selectionChangeListener.run();
            }
        });
        
        JScrollPane scrollPane = new JScrollPane(table);
        scrollPane.setBorder(null);
        scrollPane.setPreferredSize(new Dimension(800, 250));
        add(scrollPane, BorderLayout.CENTER);
    }
    
    public void setSelectionChangeListener(Runnable listener) {
        this.selectionChangeListener = listener;
    }
    
    public int getSelectedRowCount() {
        return table.getSelectedRowCount();
    }
    
    public com.mediscan.model.BmiRecord getSelectedRecord() {
        int row = table.getSelectedRow();
        if (row >= 0) {
            int modelRow = table.convertRowIndexToModel(row);
            return tableModel.getRecord(modelRow);
        }
        return null;
    }
    
    public void loadRecords(Long memberId, int days) {
        // Load all records for the member (days parameter ignored - show full history)
        tableModel.loadRecords(memberId, days);
    }
    
    /**
     * Table model for BMI records
     */
    private class BmiRecordsTableModel extends AbstractTableModel {
        private final String[] columnNames = {"Date", "BMI", "Category", "Weight (kg)", "Height (cm)", "Notes"};
        private List<BmiRecord> records = new ArrayList<>();
        
        void loadRecords(Long memberId, int days) {
            records.clear();
            
            if (memberId == null) {
                fireTableDataChanged();
                return;
            }
            
            try {
                BmiRecordDAO dao = new BmiRecordDAO();
                // Load all records, not just recent (show full history)
                records = dao.listByMember(memberId);
                // Sort by date descending (latest first)
                records.sort((a, b) -> {
                    if (a.getRecordedAt() == null && b.getRecordedAt() == null) return 0;
                    if (a.getRecordedAt() == null) return 1;
                    if (b.getRecordedAt() == null) return -1;
                    return b.getRecordedAt().compareTo(a.getRecordedAt());
                });
            } catch (Exception e) {
                System.err.println("Error loading BMI records: " + e.getMessage());
                records = new ArrayList<>();
            }
            
            fireTableDataChanged();
        }
        
        BmiRecord getRecord(int rowIndex) {
            if (rowIndex >= 0 && rowIndex < records.size()) {
                return records.get(rowIndex);
            }
            return null;
        }
        
        @Override
        public int getRowCount() {
            return records.size();
        }
        
        @Override
        public int getColumnCount() {
            return columnNames.length;
        }
        
        @Override
        public String getColumnName(int column) {
            return columnNames[column];
        }
        
        @Override
        public Object getValueAt(int rowIndex, int columnIndex) {
            if (rowIndex >= records.size()) return null;
            
            BmiRecord record = records.get(rowIndex);
            
            switch (columnIndex) {
                case 0: { // Date
                    if (record.getRecordedAt() == null) return "N/A";
                    LocalDate date = record.getRecordedAt().atZone(ZoneId.systemDefault()).toLocalDate();
                    return date.toString();
                }
                case 1: // BMI
                    return record.getBmi() != null ? String.format("%.1f", record.getBmi()) : "N/A";
                case 2: // Category
                    return record.getBmiCategory();
                case 3: // Weight
                    return record.getWeight() != null ? String.format("%.1f", record.getWeight()) : "N/A";
                case 4: // Height
                    return record.getHeight() != null ? String.format("%.1f", record.getHeight()) : "N/A";
                case 5: // Notes
                    return record.getNotes() != null ? record.getNotes() : "";
                default:
                    return null;
            }
        }
        
        @Override
        public Class<?> getColumnClass(int columnIndex) {
            return String.class;
        }
        
        @Override
        public boolean isCellEditable(int rowIndex, int columnIndex) {
            return false; // Table is not editable directly
        }
    }
    
}





