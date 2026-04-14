package com.mediscan.view;

import java.awt.*;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Date;
import javax.swing.*;

import com.formdev.flatlaf.FlatClientProperties;
import com.mediscan.dao.BmiRecordDAO;
import com.mediscan.model.BmiRecord;
import com.mediscan.model.AppEvent;
import com.mediscan.model.EventBus;
import com.mediscan.AppState;

public class BmiRecordDialog extends JDialog {
    private static final long serialVersionUID = 1L;
    
    private final Long memberId;
    private final BmiRecord record;
    private final BmiRecordDAO bmiDao = new BmiRecordDAO();
    
    private JTextField txtWeight;
    private JTextField txtHeight;
    private JSpinner spDate;
    private JTextField txtNotes;
    private JLabel lblBmiResult;
    private JButton btnSave;
    private JButton btnCancel;
    
    public BmiRecordDialog(Component parent, Long memberId, BmiRecord record) {
        super(SwingUtilities.getWindowAncestor(parent), record == null ? "Add BMI Record" : "Edit BMI Record", Dialog.ModalityType.APPLICATION_MODAL);
        this.memberId = memberId;
        this.record = record;
        
        initComponents();
        setupEventHandlers();
        
        if (record != null) {
            loadRecordData();
        } else {
            lblBmiResult.setText("Enter weight and height to calculate BMI");
            spDate.setValue(new Date());
        }
        
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        pack();
        setLocationRelativeTo(parent);
    }

    private void initComponents() {
        JPanel contentPane = new JPanel(new BorderLayout());
        contentPane.setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));
        contentPane.setBackground(AppTheme.getBackground());
        contentPane.putClientProperty(FlatClientProperties.STYLE, "arc: 16;");
        
        // Header
        JLabel lblHeader = new JLabel(record == null ? "Log New BMI" : "Update BMI Record");
        lblHeader.setFont(AppTheme.getHeaderFont());
        lblHeader.setBorder(BorderFactory.createEmptyBorder(0, 0, 20, 0));
        contentPane.add(lblHeader, BorderLayout.NORTH);

        JPanel mainPanel = new JPanel(new GridBagLayout());
        mainPanel.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(8, 8, 8, 8);
        c.fill = GridBagConstraints.HORIZONTAL;
        
        txtWeight = new JTextField(15);
        txtHeight = new JTextField(15);
        spDate = new JSpinner(new SpinnerDateModel());
        spDate.setEditor(new JSpinner.DateEditor(spDate, "yyyy-MM-dd"));
        txtNotes = new JTextField(15);
        lblBmiResult = new JLabel();

        // Style inputs
        for (JTextField f : new JTextField[]{txtWeight, txtHeight, txtNotes}) {
            f.putClientProperty(FlatClientProperties.STYLE, "arc: 8; margin: 4, 8, 4, 8;");
            f.setFont(AppTheme.getStandardFont());
        }

        int row = 0;
        addFormRow(mainPanel, "Weight (kg):", txtWeight, c, row++);
        addFormRow(mainPanel, "Height (cm):", txtHeight, c, row++);
        addFormRow(mainPanel, "Date:", spDate, c, row++);
        addFormRow(mainPanel, "Notes:", txtNotes, c, row++);
        
        c.gridx = 0; c.gridy = row; c.gridwidth = 2;
        lblBmiResult.setFont(AppTheme.getSubHeaderFont());
        lblBmiResult.setBorder(BorderFactory.createEmptyBorder(10, 0, 10, 0));
        mainPanel.add(lblBmiResult, c);
        
        contentPane.add(mainPanel, BorderLayout.CENTER);
        
        // Buttons
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        buttonPanel.setOpaque(false);
        btnSave = new JButton(record == null ? "Save Record" : "Update Record");
        btnSave.setBackground(AppTheme.PRIMARY);
        btnSave.setForeground(Color.WHITE);
        btnSave.putClientProperty(FlatClientProperties.STYLE, "arc: 8; margin: 8, 16, 8, 16; font: bold;");
        
        btnCancel = new JButton("Cancel");
        btnCancel.putClientProperty(FlatClientProperties.STYLE, "arc: 8; margin: 8, 16, 8, 16;");
        
        buttonPanel.setBorder(BorderFactory.createEmptyBorder(20, 0, 0, 0));
        buttonPanel.add(btnCancel);
        buttonPanel.add(btnSave);
        
        contentPane.add(buttonPanel, BorderLayout.SOUTH);
        setContentPane(contentPane);

        // Real-time BMI calculation listener
        javax.swing.event.DocumentListener dl = new javax.swing.event.DocumentListener() {
            public void changedUpdate(javax.swing.event.DocumentEvent e) { calculateBmi(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { calculateBmi(); }
            public void insertUpdate(javax.swing.event.DocumentEvent e) { calculateBmi(); }
        };
        txtWeight.getDocument().addDocumentListener(dl);
        txtHeight.getDocument().addDocumentListener(dl);
    }
    
    private void addFormRow(JPanel panel, String label, Component input, GridBagConstraints c, int row) {
        c.gridy = row;
        c.gridx = 0;
        c.weightx = 0.0;
        c.gridwidth = 1;
        JLabel l = new JLabel(label);
        l.setFont(AppTheme.getStandardFont());
        panel.add(l, c);
        
        c.gridx = 1;
        c.weightx = 1.0;
        panel.add(input, c);
    }

    private void loadRecordData() {
        if (record.getWeight() != null) {
            txtWeight.setText(String.format("%.1f", record.getWeight()));
        }
        if (record.getHeight() != null) {
            txtHeight.setText(String.format("%.1f", record.getHeight()));
        }
        if (record.getRecordedAt() != null) {
            spDate.setValue(Date.from(record.getRecordedAt()));
        }
        if (record.getNotes() != null) {
            txtNotes.setText(record.getNotes());
        }
        calculateBmi();
    }
    
    private void setupEventHandlers() {
        btnSave.addActionListener(event -> saveBmiRecord());
        btnCancel.addActionListener(event -> dispose());
    }
    
    private void calculateBmi() {
        try {
            String weightText = txtWeight.getText().trim();
            String heightText = txtHeight.getText().trim();
            
            if (weightText.isEmpty() || heightText.isEmpty()) {
                lblBmiResult.setText("Enter weight and height to calculate BMI");
                lblBmiResult.setForeground(AppTheme.getTextColor());
                return;
            }
            
            double weight = Double.parseDouble(weightText);
            double height = Double.parseDouble(heightText);
            
            if (weight <= 0 || height <= 0) {
                lblBmiResult.setText("Weight and height must be positive numbers");
                lblBmiResult.setForeground(AppTheme.DANGER);
                return;
            }
            
            double heightInMeters = height / 100.0;
            double bmi = weight / (heightInMeters * heightInMeters);
            
            String category;
            Color color;
            if (bmi < 18.5) {
                category = "Underweight";
                color = AppTheme.INFO;
            } else if (bmi < 25) {
                category = "Normal";
                color = AppTheme.SUCCESS;
            } else if (bmi < 30) {
                category = "Overweight";
                color = AppTheme.WARNING;
            } else {
                category = "Obese";
                color = AppTheme.DANGER;
            }
            
            lblBmiResult.setText(String.format("Result: %.1f — %s", bmi, category));
            lblBmiResult.setForeground(color);
                
        } catch (NumberFormatException ex) {
            lblBmiResult.setText("Please enter valid numbers");
            lblBmiResult.setForeground(AppTheme.DANGER);
        }
    }
    
    private void saveBmiRecord() {
        try {
            String weightText = txtWeight.getText().trim();
            String heightText = txtHeight.getText().trim();
            String notes = txtNotes.getText().trim();
            
            if (weightText.isEmpty() || heightText.isEmpty()) {
                // FIX: ToastNotification.show takes 3 args: (Window, String, Type)
                ToastNotification.show(
                    SwingUtilities.getWindowAncestor(this),
                    "Please enter both weight and height.",
                    ToastNotification.Type.ERROR
                );
                return;
            }
            
            double weight = Double.parseDouble(weightText);
            double height = Double.parseDouble(heightText);
            
            if (weight <= 0 || height <= 0) {
                ToastNotification.show(
                    SwingUtilities.getWindowAncestor(this),
                    "Weight and height must be positive numbers.",
                    ToastNotification.Type.ERROR
                );
                return;
            }
            
            Date selectedDate = (Date) spDate.getValue();
            Instant recordInstant = selectedDate.toInstant();
            
            if (record == null) {
                // ADD mode
                BmiRecord newRecord = new BmiRecord(memberId, weight, height, notes.isEmpty() ? null : notes);
                newRecord.setRecordedAt(recordInstant);
                bmiDao.insert(newRecord);
                // FIX: EventBus is now imported — this call works
                EventBus.post(AppEvent.BMI_RECORD_ADDED, newRecord);
                ToastNotification.show(
                    SwingUtilities.getWindowAncestor(this),
                    "BMI record successfully added.",
                    ToastNotification.Type.SUCCESS
                );
            } else {
                // EDIT mode
                record.setWeight(weight);
                record.setHeight(height);
                record.setRecordedAt(recordInstant);
                record.setNotes(notes.isEmpty() ? null : notes);
                bmiDao.update(record);
                // FIX: EventBus is now imported — this call works
                EventBus.post(AppEvent.BMI_RECORD_UPDATED, record);
                ToastNotification.show(
                    SwingUtilities.getWindowAncestor(this),
                    "BMI record successfully updated.",
                    ToastNotification.Type.SUCCESS
                );
            }
            
            dispose();
            
        } catch (NumberFormatException ex) {
            ToastNotification.show(
                SwingUtilities.getWindowAncestor(this),
                "Please enter valid numbers for weight and height.",
                ToastNotification.Type.ERROR
            );
        } catch (SQLException ex) {
            // FIX: show() only takes 3 args — combine title + message into one string
            ToastNotification.show(
                SwingUtilities.getWindowAncestor(this),
                "Database error: " + ex.getMessage(),
                ToastNotification.Type.ERROR
            );
        } catch (Exception ex) {
            ToastNotification.show(
                SwingUtilities.getWindowAncestor(this),
                "Error: " + ex.getMessage(),
                ToastNotification.Type.ERROR
            );
        }
    }
}
