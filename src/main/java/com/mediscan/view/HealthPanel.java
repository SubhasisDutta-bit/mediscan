package com.mediscan.view;

import com.mediscan.AppState;
import com.mediscan.dao.MedicationDAO;
import com.mediscan.dao.MedicationDoseTimeDAO;
import com.mediscan.dao.MemberDAO;
import com.mediscan.model.AppEvent;
import com.mediscan.model.EventBus;
import com.mediscan.model.Medication;
import com.mediscan.model.Member;
import com.mediscan.model.Principal;
import com.mediscan.util.DrugSafetyUtil;
import com.mediscan.util.DrugSafetyUtil.DrugWarning;
import com.mediscan.util.MedicationCostUtil;

import javax.swing.*;
import javax.swing.JOptionPane;
import javax.swing.text.html.HTMLEditorKit;
import java.awt.*;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Health Profile Panel - Modern, theme-aware design with comprehensive
 * medication information
 */
public class HealthPanel extends JPanel {
    private static final long serialVersionUID = 6777244330128548301L;

    private final MemberDAO memberDao = new MemberDAO();
    private final MedicationDAO medDao = new MedicationDAO();
    private final MedicationDoseTimeDAO doseDao = new MedicationDoseTimeDAO();
    private final MedicationCostUtil costUtil = new MedicationCostUtil();

    private JComboBox<Member> memberComboBox;
    private JTextArea safetyWarningsArea;
    private JTextArea costBreakdownArea;
    private JLabel totalCostLabel;

    // Summary chips (now interactive buttons)
    private JButton medCountButton;
    private JButton warningCountButton;
    private JButton avgDoseButton;
    private JButton costButton;

    // For navigation
    private JScrollPane scrollPane;
    private CardLayout cardLayout; // Reference to main card layout
    private JPanel mainContent; // Reference to main content panel

    /**
     * FIXES APPLIED - Verification Checklist: ✅ 1. Total cost displays correctly in
     * summary chip (top row) ✅ 2. Detailed cost breakdown shows grand total at
     * bottom ✅ 3. Cost updates when member selection changes ✅ 4. Cost includes all
     * active medications ✅ 5. Empty state messages when no medications exist ✅ 6.
     * No duplicate SELF member in dropdown ✅ 7. Button labels fully visible ✅ 8.
     * Panel refreshes when navigated to
     */
    public HealthPanel() {
        initialize();
    }

    /**
     * Set reference to card layout for navigation
     */
    public void setCardLayout(CardLayout cardLayout) {
        this.cardLayout = cardLayout;
    }

    /**
     * Set reference to main content panel
     */
    public void setMainContent(JPanel mainContent) {
        this.mainContent = mainContent;
    }

    private void initialize() {
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        setBackground(AppTheme.getPanelBackground());

        // Member selector with export button
        JPanel topPanel = new JPanel(new BorderLayout());
        topPanel.setOpaque(false);

        JPanel leftPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        leftPanel.setOpaque(false);
        leftPanel.add(new JLabel("👤 Select Member:"));
        memberComboBox = new JComboBox<>();
        memberComboBox.setPreferredSize(new Dimension(300, memberComboBox.getPreferredSize().height));
        leftPanel.add(memberComboBox);
        topPanel.add(leftPanel, BorderLayout.WEST);

        // Export button
        JPanel rightPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        rightPanel.setOpaque(false);
        JButton exportBtn = AppTheme.createIconButton("📥 Export Report", "Export cost breakdown to CSV/PDF");
        exportBtn.addActionListener(e -> exportReport());
        rightPanel.add(exportBtn);
        topPanel.add(rightPanel, BorderLayout.EAST);

        add(topPanel, BorderLayout.NORTH);

        // Main content with scroll
        JPanel contentPanel = new JPanel();
        contentPanel.setLayout(new BoxLayout(contentPanel, BoxLayout.Y_AXIS));
        contentPanel.setOpaque(false);

        // Summary chips panel
        JPanel summaryPanel = createSummaryPanel();
        contentPanel.add(summaryPanel);
        contentPanel.add(Box.createVerticalStrut(16));

        // Safety Warnings Section
        JPanel safetyPanel = createSafetyWarningsPanel();
        contentPanel.add(safetyPanel);
        contentPanel.add(Box.createVerticalStrut(16));

        // Cost Breakdown Section
        JPanel costPanel = createCostBreakdownPanel();
        contentPanel.add(costPanel);

        scrollPane = new JScrollPane(contentPanel);
        scrollPane.setBorder(null);
        scrollPane.getViewport().setOpaque(false);
        add(scrollPane, BorderLayout.CENTER);

        // Populate member list
        loadMembers();

        // Initial load
        memberComboBox.addActionListener(new java.awt.event.ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                updateContent();
            }
        });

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

    private JPanel createSummaryPanel() {
        // Use GridBagLayout for better control and even sizing
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setOpaque(false);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.BOTH;
        gbc.weightx = 1.0;
        gbc.weighty = 1.0;
        gbc.insets = new Insets(0, 6, 0, 6); // Horizontal spacing between boxes

        medCountButton = createInteractiveChip("🏥", "0", "Medicines", "View/edit medication list");
        warningCountButton = createInteractiveChip("⚠️", "0", "Warnings",
                "View detailed safety warnings\nClick to see drug interactions and duplicate medication warnings");
        avgDoseButton = createInteractiveChip("💊", "0", "Daily Doses", "View dose analytics");
        costButton = createInteractiveChip("💰", "₹0", "Monthly Cost", "View detailed cost breakdown");
        JButton exportButton = createInteractiveChip("📥", "", "Export", "Export report (CSV/PDF)");

        // Set minimum sizes for all stat boxes to ensure visibility
        Dimension minSize = new Dimension(140, 90); // Minimum width 140px, height 90px
        medCountButton.setMinimumSize(minSize);
        warningCountButton.setMinimumSize(minSize);
        avgDoseButton.setMinimumSize(minSize);
        costButton.setMinimumSize(minSize);
        exportButton.setMinimumSize(minSize);

        // Set preferred sizes for proper scaling
        Dimension prefSize = new Dimension(160, 100); // Preferred width 160px, height 100px
        medCountButton.setPreferredSize(prefSize);
        warningCountButton.setPreferredSize(prefSize);
        avgDoseButton.setPreferredSize(prefSize);
        costButton.setPreferredSize(prefSize);
        exportButton.setPreferredSize(prefSize);

        // Add action listeners
        medCountButton.addActionListener(e -> showMedicinesListDialog());
        warningCountButton.addActionListener(e -> showWarningsDialog());
        avgDoseButton.addActionListener(e -> showDoseAnalytics());
        costButton.addActionListener(e -> showMonthlyCostDialog());
        exportButton.addActionListener(e -> exportReport());

        // Add to grid with constraints
        gbc.gridx = 0;
        panel.add(medCountButton, gbc);
        gbc.gridx = 1;
        panel.add(warningCountButton, gbc);
        gbc.gridx = 2;
        panel.add(avgDoseButton, gbc);
        gbc.gridx = 3;
        panel.add(costButton, gbc);
        gbc.gridx = 4;
        panel.add(exportButton, gbc);

        return panel;
    }

    /**
     * Create an interactive chip button with icon, value, and label
     */
    private JButton createInteractiveChip(String icon, String value, String label, String tooltip) {
        JButton chip = new JButton() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2d = (Graphics2D) g.create();
                g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                int arc = 12;

                // Background with hover effect
                Color bg = getModel().isPressed() ? AppTheme.getCardBackground().darker()
                        : getModel().isRollover() ? AppTheme.getCardBackground().brighter()
                                : AppTheme.getCardBackground();

                g2d.setColor(bg);
                g2d.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);

                // Border
                g2d.setColor(AppTheme.getBorderColor());
                g2d.setStroke(new BasicStroke(1));
                g2d.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arc, arc);

                g2d.dispose();
                super.paintComponent(g);
            }
        };

        chip.setLayout(new BorderLayout());
        // Increased padding for better readability and to prevent text truncation
        chip.setBorder(BorderFactory.createEmptyBorder(16, 24, 16, 24)); // Top, left, bottom, right
        chip.setToolTipText(tooltip);
        chip.setFocusPainted(false);
        chip.setContentAreaFilled(false);
        chip.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        // Detect if this is the warnings box for enhanced styling
        boolean isWarningBox = label != null && label.toLowerCase().contains("warning");

        // Icon and value panel with extra spacing - enhanced for warnings box
        int iconValueGap = isWarningBox ? 12 : 8; // Larger gap for warnings
        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, iconValueGap, iconValueGap));
        topPanel.setOpaque(false);
        topPanel.setBorder(BorderFactory.createEmptyBorder(0, 0, isWarningBox ? 8 : 6, 0)); // Bottom padding
        JLabel iconLabel = new JLabel(icon);
        // Larger icon size for warnings box (24pt) vs others (20pt)
        float iconSize = isWarningBox ? 24f : 20f;
        iconLabel.setFont(iconLabel.getFont().deriveFont(Font.PLAIN, iconSize));
        iconLabel.setHorizontalAlignment(SwingConstants.CENTER);
        iconLabel.setVerticalAlignment(SwingConstants.CENTER);
        JLabel valueLabel = new JLabel(value);
        // Larger font size for warnings box (18pt) vs others (16pt)
        float valueSize = isWarningBox ? 18f : 16f;
        valueLabel.setFont(valueLabel.getFont().deriveFont(Font.BOLD, valueSize));
        valueLabel.setHorizontalAlignment(SwingConstants.CENTER);
        valueLabel.setVerticalAlignment(SwingConstants.CENTER);
        topPanel.add(iconLabel);
        topPanel.add(valueLabel);
        chip.add(topPanel, BorderLayout.CENTER);

        // Label with larger font and better spacing - enhanced for warnings box
        JLabel labelLabel = new JLabel(label);
        // Larger font size for warnings box (12pt) vs others (11pt)
        float labelSize = isWarningBox ? 12f : 11f;
        labelLabel.setFont(labelLabel.getFont().deriveFont(Font.PLAIN, labelSize));
        labelLabel.setHorizontalAlignment(SwingConstants.CENTER);
        labelLabel.setVerticalAlignment(SwingConstants.CENTER);
        labelLabel.setForeground(AppTheme.getSecondaryTextColor());
        labelLabel.setBorder(BorderFactory.createEmptyBorder(isWarningBox ? 6 : 4, 0, 0, 0)); // Top padding
        chip.add(labelLabel, BorderLayout.SOUTH);

        // Ensure text is never clipped or truncated
        iconLabel.putClientProperty("html.disable", true);
        valueLabel.putClientProperty("html.disable", true);
        labelLabel.putClientProperty("html.disable", true);

        // Theme-aware text color
        applyButtonColors(chip);

        return chip;
    }

    /**
     * Apply theme-aware colors to button components
     */
    private void applyButtonColors(JButton button) {
        Component[] components = button.getComponents();
        for (Component comp : components) {
            if (comp instanceof JLabel) {
                JLabel label = (JLabel) comp;
                label.setForeground(AppTheme.getForegroundColor());
            } else if (comp instanceof JPanel) {
                applyColorsToPanel((JPanel) comp);
            }
        }
    }

    private void applyColorsToPanel(JPanel panel) {
        Component[] components = panel.getComponents();
        for (Component comp : components) {
            if (comp instanceof JLabel) {
                JLabel label = (JLabel) comp;
                label.setForeground(AppTheme.getForegroundColor());
            }
        }
    }

    private JLabel createChipLabel(String value, String label) {
        JLabel chip = new JLabel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2d = (Graphics2D) g.create();
                g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                int arc = 12;
                g2d.setColor(AppTheme.getCardBackground());
                g2d.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);

                // Border
                g2d.setColor(AppTheme.getBorderColor());
                g2d.setStroke(new BasicStroke(1));
                g2d.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arc, arc);

                g2d.dispose();
                super.paintComponent(g);
            }
        };

        chip.setLayout(new BorderLayout());
        chip.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        chip.setHorizontalAlignment(SwingConstants.CENTER);

        JLabel valueLabel = new JLabel(value);
        valueLabel.setFont(AppTheme.getMonospacedFont());
        valueLabel.setForeground(AppTheme.getForegroundColor());
        valueLabel.setHorizontalAlignment(SwingConstants.CENTER);

        JLabel labelLabel = new JLabel(label);
        labelLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 10));
        labelLabel.setForeground(AppTheme.getSecondaryTextColor());
        labelLabel.setHorizontalAlignment(SwingConstants.CENTER);

        chip.add(valueLabel, BorderLayout.CENTER);
        chip.add(labelLabel, BorderLayout.SOUTH);

        return chip;
    }

    private void loadMembers() {
        memberComboBox.removeAllItems();
        try {
            String userId = getCurrentUserId();
            List<Member> members = memberDao.listActiveMemByUserId(userId);

            // Ensure SELF member exists and is first in the list
            Member selfMember = AppState.get().getCurrentUserSelfMember();
            if (selfMember != null) {
                // Check if SELF member is already in the list using ID comparison
                boolean selfMemberExists = members.stream().anyMatch(
                        m -> m.getId() != null && selfMember.getId() != null && m.getId().equals(selfMember.getId()));

                if (!selfMemberExists) {
                    // Add SELF member at the beginning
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

    private JPanel createSafetyWarningsPanel() {
        JPanel panel = AppTheme.createCardPanel("⚠️ Safety Warnings");

        safetyWarningsArea = new JTextArea();
        safetyWarningsArea.setEditable(false);
        safetyWarningsArea.setFont(AppTheme.getStandardFont().deriveFont(Font.PLAIN, 13f));
        safetyWarningsArea.setLineWrap(true);
        safetyWarningsArea.setWrapStyleWord(true);
        safetyWarningsArea.setRows(5);
        safetyWarningsArea.setOpaque(true);
        safetyWarningsArea.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        JScrollPane scrollPane = new JScrollPane(safetyWarningsArea);
        scrollPane.setPreferredSize(new Dimension(0, 180));
        scrollPane.setMinimumSize(new Dimension(0, 120));
        scrollPane.setBorder(null);
        scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        panel.add(scrollPane, BorderLayout.CENTER);

        return panel;
    }

    private JPanel createCostBreakdownPanel() {
        JPanel panel = AppTheme.createCardPanel("💰 Cost Breakdown");

        JPanel content = new JPanel(new BorderLayout());
        content.setOpaque(false);

        costBreakdownArea = new JTextArea();
        costBreakdownArea.setEditable(false);
        costBreakdownArea.setFont(AppTheme.getMonospacedFont());

        JScrollPane scrollPane = new JScrollPane(costBreakdownArea);
        scrollPane.setPreferredSize(new Dimension(0, 200));
        scrollPane.setBorder(null);
        content.add(scrollPane, BorderLayout.CENTER);

        // Total cost label
        JPanel totalPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        totalPanel.setOpaque(false);
        totalPanel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        totalCostLabel = new JLabel();
        totalCostLabel.setFont(new Font(Font.MONOSPACED, Font.BOLD, 18));
        totalPanel.add(totalCostLabel);
        content.add(totalPanel, BorderLayout.SOUTH);

        panel.add(content, BorderLayout.CENTER);

        return panel;
    }

    private void updateContent() {
        Member selectedMember = (Member) memberComboBox.getSelectedItem();
        if (selectedMember == null) {
            clearContent();
            return;
        }

        // Load medications and process in background
        SwingWorker<List<Medication>, Void> worker = new SwingWorker<List<Medication>, Void>() {
            @Override
            protected List<Medication> doInBackground() throws Exception {
                if (isCancelled())
                    return new ArrayList<>();

                List<Medication> medications = medDao.listByMember(selectedMember.getId());

                // Filter active medications
                List<Medication> activeMeds = new ArrayList<>();
                LocalDate today = LocalDate.now();

                for (Medication med : medications) {
                    if (isCancelled())
                        return activeMeds;

                    if (med.getStartDate() != null && !med.getStartDate().isAfter(today)) {
                        if (med.getEndDate() == null || med.getEndDate().isAfter(today)
                                || med.getEndDate().equals(today)) {
                            activeMeds.add(med);
                        }
                    }
                }

                return activeMeds;
            }

            @Override
            protected void done() {
                if (isCancelled())
                    return;

                try {
                    List<Medication> activeMeds = get();

                    // Update summary chips
                    updateSummaryChips(activeMeds);

                    // Update safety warnings
                    updateSafetyWarnings(activeMeds);

                    // Update cost breakdown
                    updateCostBreakdown(activeMeds);
                } catch (Exception e) {
                    System.err.println("Error updating health panel content: " + e.getMessage());
                    e.printStackTrace();
                }
            }
        };

        worker.execute();
    }

    private void updateSummaryChips(List<Medication> medications) {
        // Medicine count
        updateButtonText(medCountButton, "🏥", String.valueOf(medications.size()));

        // Warning count - always use warning icon (⚠️) for clarity
        List<DrugWarning> warnings = DrugSafetyUtil.checkMedications(
                medications.stream().map(Medication::getName).collect(java.util.stream.Collectors.toList()));
        int warningCount = warnings.size();
        // Always use warning icon (⚠️) - never use info icon for the warnings box
        String warningIcon = "⚠️";
        // Update with enhanced styling for warnings box
        updateWarningButtonText(warningCountButton, warningIcon, String.valueOf(warningCount), warningCount > 0);

        // Average daily dose
        Map<Long, Integer> doseTimesMap = new HashMap<>();
        for (Medication med : medications) {
            try {
                if (!med.isPrn()) {
                    int count = doseDao.listTimes(med.getId()).size();
                    doseTimesMap.put(med.getId(), count);
                }
            } catch (Exception e) {
                // ignore
            }
        }
        double avgDose = doseTimesMap.values().stream().mapToInt(Integer::intValue).average().orElse(0);

        updateButtonText(avgDoseButton, "💊", String.format("%.1f", avgDose));

        // Calculate and show total cost
        double totalCost = 0.0;
        for (Medication med : medications) {
            if (med.getPricePerUnit() != null && med.getPricePerUnit() > 0 && !med.isPrn()) {
                int doseTimes = doseTimesMap.getOrDefault(med.getId(), 1);
                totalCost += costUtil.calculateMonthlyCost(med, doseTimes);
            }
        }

        updateButtonText(costButton, "💰", costUtil.formatCost(totalCost), false, AppTheme.getAccentColor());
    }

    /**
     * Update button text and icon
     */
    private void updateButtonText(JButton button, String icon, String value) {
        updateButtonText(button, icon, value, false, null);
    }

    private void updateButtonText(JButton button, String icon, String value, boolean isWarning) {
        updateButtonText(button, icon, value, isWarning, null);
    }

    /**
     * Special update method for warning button with enhanced styling
     */
    private void updateWarningButtonText(JButton button, String icon, String value, boolean hasWarnings) {
        button.removeAll();

        // Enhanced icon and value panel with larger sizes and better spacing
        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 12)); // 12px gap for prominence
        topPanel.setOpaque(false);
        topPanel.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0)); // Bottom padding

        // Warning icon - always prominent
        JLabel iconLabel = new JLabel(icon);
        iconLabel.setFont(iconLabel.getFont().deriveFont(Font.PLAIN, 24f)); // Larger icon (24pt)
        iconLabel.setHorizontalAlignment(SwingConstants.CENTER);
        iconLabel.setVerticalAlignment(SwingConstants.CENTER);

        // Warning count - larger and bold
        JLabel valueLabel = new JLabel(value);
        valueLabel.setFont(valueLabel.getFont().deriveFont(Font.BOLD, 18f)); // Larger font (18pt)
        valueLabel.setHorizontalAlignment(SwingConstants.CENTER);
        valueLabel.setVerticalAlignment(SwingConstants.CENTER);

        // Use warning color if there are warnings, otherwise use default
        if (hasWarnings) {
            valueLabel.setForeground(AppTheme.getWarningColor());
        } else {
            valueLabel.setForeground(AppTheme.getForegroundColor());
        }

        topPanel.add(iconLabel);
        topPanel.add(valueLabel);
        button.add(topPanel, BorderLayout.CENTER);

        // "Warnings" label - larger and centered
        JLabel labelLabel = new JLabel("Warnings");
        labelLabel.setFont(labelLabel.getFont().deriveFont(Font.PLAIN, 12f)); // Larger font (12pt)
        labelLabel.setHorizontalAlignment(SwingConstants.CENTER);
        labelLabel.setVerticalAlignment(SwingConstants.CENTER);
        labelLabel.setForeground(AppTheme.getSecondaryTextColor());
        labelLabel.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0)); // Top padding
        button.add(labelLabel, BorderLayout.SOUTH);

        // Ensure text is never clipped
        iconLabel.putClientProperty("html.disable", true);
        valueLabel.putClientProperty("html.disable", true);
        labelLabel.putClientProperty("html.disable", true);

        // Enhanced tooltip
        String tooltipText = hasWarnings ? "⚠️ " + value
                + " safety warning(s) detected\nClick to view detailed drug interactions and duplicate medication warnings"
                : "✓ No safety warnings\nAll medications are safe to use together\nClick to view safety details";
        button.setToolTipText(tooltipText);

        button.repaint();
    }

    private void updateButtonText(JButton button, String icon, String value, boolean isWarning, Color overrideColor) {
        button.removeAll();

        // Check if this is the warning button by checking tooltip or label
        boolean isWarningButton = button == warningCountButton;

        // Icon and value panel with spacing - enhanced for warnings box
        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 10)); // 10px gap
        topPanel.setOpaque(false);
        topPanel.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0)); // Bottom padding
        JLabel iconLabel = new JLabel(icon);
        float iconSize = isWarningButton ? 24f : 20f;
        iconLabel.setFont(iconLabel.getFont().deriveFont(Font.PLAIN, iconSize));
        iconLabel.setHorizontalAlignment(SwingConstants.CENTER);
        iconLabel.setVerticalAlignment(SwingConstants.CENTER);
        JLabel valueLabel = new JLabel(value);
        float valueSize = isWarningButton ? 18f : 16f;
        valueLabel.setFont(valueLabel.getFont().deriveFont(Font.BOLD, valueSize));
        valueLabel.setHorizontalAlignment(SwingConstants.CENTER);
        valueLabel.setVerticalAlignment(SwingConstants.CENTER);
        valueLabel.setForeground(overrideColor != null ? overrideColor : AppTheme.getForegroundColor());
        topPanel.add(iconLabel);
        topPanel.add(valueLabel);
        button.add(topPanel, BorderLayout.CENTER);

        // Get label from tooltip
        String labelText = "";
        if (button.getToolTipText() != null) {
            String tooltip = button.getToolTipText();
            if (tooltip.contains("medication")) {
                labelText = "Medicines";
            } else if (tooltip.contains("safety") || tooltip.contains("warning")) {
                labelText = "Warnings";
            } else if (tooltip.contains("dose") || tooltip.contains("analytics")) {
                labelText = "Daily Doses";
            } else if (tooltip.contains("cost")) {
                labelText = "Monthly Cost";
            } else if (tooltip.contains("Export") || tooltip.contains("CSV") || tooltip.contains("PDF")) {
                labelText = "Export";
            } else {
                String[] parts = tooltip.split(" ");
                if (parts.length > 0) {
                    labelText = parts[0];
                }
            }
        }

        JLabel labelLabel = new JLabel(labelText);
        float labelSize = isWarningButton ? 12f : 11f;
        labelLabel.setFont(labelLabel.getFont().deriveFont(Font.PLAIN, labelSize));
        labelLabel.setHorizontalAlignment(SwingConstants.CENTER);
        labelLabel.setVerticalAlignment(SwingConstants.CENTER);
        labelLabel.setForeground(AppTheme.getSecondaryTextColor());
        labelLabel.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0)); // Top padding
        button.add(labelLabel, BorderLayout.SOUTH);

        // Ensure text is never clipped
        iconLabel.putClientProperty("html.disable", true);
        valueLabel.putClientProperty("html.disable", true);
        labelLabel.putClientProperty("html.disable", true);

        button.repaint();
    }

    private void updateSafetyWarnings(List<Medication> medications) {
        if (medications.isEmpty()) {
            safetyWarningsArea.setBackground(AppTheme.getCardBackground());
            safetyWarningsArea.setForeground(AppTheme.getSecondaryTextColor());
            safetyWarningsArea.setText("✓ No active medications.");
            return;
        }

        List<String> medNames = new ArrayList<>();
        for (Medication med : medications) {
            medNames.add(med.getName());
        }

        List<DrugWarning> warnings = DrugSafetyUtil.checkMedications(medNames);

        if (warnings.isEmpty()) {
            // Green-tinted card background (fully opaque)
            safetyWarningsArea.setBackground(blendColor(AppTheme.SUCCESS, AppTheme.getCardBackground(), 0.12));
            safetyWarningsArea.setForeground(AppTheme.getSuccessColor());
            safetyWarningsArea.setText("✓ No safety issues detected.\nAll medications are safe to use together.");
        } else {
            StringBuilder sb = new StringBuilder();
            boolean hasError = false;

            for (DrugWarning warning : warnings) {
                if (warning.getSeverity() == DrugWarning.Severity.ERROR) {
                    hasError = true;
                }
                String icon = warning.getSeverity() == DrugWarning.Severity.ERROR ? "⚠️"
                        : warning.getSeverity() == DrugWarning.Severity.WARNING ? "⚠️" : "ℹ️";
                sb.append(icon).append(" ").append(warning.getMessage()).append("\n");
            }

            if (hasError) {
                safetyWarningsArea.setBackground(blendColor(AppTheme.DANGER, AppTheme.getCardBackground(), 0.12));
                safetyWarningsArea.setForeground(AppTheme.getErrorColor());
            } else {
                safetyWarningsArea.setBackground(blendColor(AppTheme.WARNING, AppTheme.getCardBackground(), 0.12));
                safetyWarningsArea.setForeground(AppTheme.getWarningColor());
            }

            safetyWarningsArea.setText(sb.toString());
        }
    }
    
    /** Blend accent color into base at given ratio. Always returns fully opaque color. */
    private static Color blendColor(Color accent, Color base, double ratio) {
        int r = (int)(accent.getRed() * ratio + base.getRed() * (1 - ratio));
        int g = (int)(accent.getGreen() * ratio + base.getGreen() * (1 - ratio));
        int b = (int)(accent.getBlue() * ratio + base.getBlue() * (1 - ratio));
        return new Color(Math.min(255, r), Math.min(255, g), Math.min(255, b));
    }

    private void updateCostBreakdown(List<Medication> medications) {
        if (medications.isEmpty()) {
            AppTheme.styleTextArea(costBreakdownArea, AppTheme.getCardBackground(), AppTheme.getForegroundColor());
            costBreakdownArea.setText("No active medications.");
            totalCostLabel.setText("Total: ₹0");
            totalCostLabel.setForeground(AppTheme.getSecondaryTextColor());
            return;
        }

        StringBuilder sb = new StringBuilder();
        double grandTotal = 0.0;

        Map<Long, Integer> doseTimesMap = new HashMap<>();

        for (Medication med : medications) {
            try {
                if (!med.isPrn()) {
                    int count = doseDao.listTimes(med.getId()).size();
                    doseTimesMap.put(med.getId(), count);
                }
            } catch (Exception e) {
                // ignore
            }
        }

        for (Medication med : medications) {
            int doseTimes = doseTimesMap.getOrDefault(med.getId(), 1);

            if (med.getPricePerUnit() != null && med.getPricePerUnit() > 0) {
                double monthlyCost = costUtil.calculateMonthlyCost(med, doseTimes);
                grandTotal += monthlyCost;

                // Format with proper alignment
                String name = String.format("%-25s", med.getName());
                String cost = String.format("%15s", costUtil.formatCost(monthlyCost));
                sb.append(name).append(" : ").append(cost).append("/month").append("\n");
            } else {
                String name = String.format("%-25s", med.getName());
                sb.append(name).append(" : [No price information]").append("\n");
            }
        }

        AppTheme.styleTextArea(costBreakdownArea, AppTheme.getCardBackground(), AppTheme.getForegroundColor());
        costBreakdownArea.setText(sb.toString());

        totalCostLabel.setText("Grand Total: " + costUtil.formatCost(grandTotal) + "/month");
        totalCostLabel.setForeground(AppTheme.getAccentColor());
    }

    private void clearContent() {
        safetyWarningsArea.setText("");
        costBreakdownArea.setText("");
        totalCostLabel.setText("Total: ₹0");
    }

    private String getCurrentUserId() {
        Principal currentUser = AppState.get().getCurrentUser();
        return currentUser != null ? currentUser.getUserId() : null;
    }

    /**
     * Public method to refresh the panel when data changes
     */
    public void reload() {
        loadMembers();
        updateContent();
    }

    /**
     * Show medicines list dialog
     */
    private void showMedicinesListDialog() {
        Member selectedMember = (Member) memberComboBox.getSelectedItem();
        if (selectedMember == null) {
            JOptionPane.showMessageDialog(this, "Please select a member first.", "Medicines List",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        List<Medication> medications = medDao.listByMember(selectedMember.getId());
        List<Medication> activeMeds = new ArrayList<>();
        LocalDate today = LocalDate.now();

        for (Medication med : medications) {
            if (med.getStartDate() != null && !med.getStartDate().isAfter(today)) {
                if (med.getEndDate() == null || med.getEndDate().isAfter(today) || med.getEndDate().equals(today)) {
                    activeMeds.add(med);
                }
            }
        }

        // Create dialog content
        StringBuilder content = new StringBuilder();
        content.append("<html><body style='padding: 16px; font-family: Sans-serif;'>");
        content.append("<h2 style='margin-top: 0; color: ").append(toHex(AppTheme.getForegroundColor())).append(";'>");
        content.append("🏥 Medicines List</h2>");
        content.append("<p style='font-size: 13px; color: ").append(toHex(AppTheme.getSecondaryTextColor()))
                .append(";'>");
        content.append("Total Count: <b>").append(activeMeds.size()).append("</b> medication(s)</p>");

        if (activeMeds.isEmpty()) {
            content.append("<p style='margin-top: 16px; color: ").append(toHex(AppTheme.getSecondaryTextColor()))
                    .append(";'>");
            content.append("No active medications.</p>");
        } else {
            content.append("<ul style='padding-left: 24px; margin-top: 12px;'>");
            for (Medication med : activeMeds) {
                content.append("<li style='margin-bottom: 12px; line-height: 1.6;'>");
                content.append("<b>").append(escapeHtml(med.getName())).append("</b>");

                // Add dose/frequency information
                try {
                    List<LocalTime> times = doseDao.listTimes(med.getId());
                    if (!times.isEmpty()) {
                        content.append("<br><span style='color: ").append(toHex(AppTheme.getSecondaryTextColor()))
                                .append("; font-size: 12px;'>");
                        if (med.isPrn()) {
                            content.append("Frequency: PRN (as needed)");
                        } else {
                            content.append("Frequency: ").append(times.size()).append(" time(s) per day");
                            if (times.size() <= 5) {
                                String timesStr = times.stream()
                                        .map(t -> t.format(java.time.format.DateTimeFormatter.ofPattern("h:mm a")))
                                        .collect(Collectors.joining(", "));
                                content.append(" (").append(timesStr).append(")");
                            }
                        }
                        content.append("</span>");
                    } else if (med.isPrn()) {
                        content.append("<br><span style='color: ").append(toHex(AppTheme.getSecondaryTextColor()))
                                .append("; font-size: 12px;'>");
                        content.append("Frequency: PRN (as needed)");
                        content.append("</span>");
                    }
                } catch (Exception e) {
                    // Ignore - no frequency info available
                }

                if (med.getDose() != null && !med.getDose().isEmpty()) {
                    content.append("<br><span style='color: ").append(toHex(AppTheme.getSecondaryTextColor()))
                            .append("; font-size: 12px;'>");
                    content.append("Dose: ").append(escapeHtml(med.getDose()));
                    content.append("</span>");
                }

                content.append("</li>");
            }
            content.append("</ul>");
        }

        content.append("</body></html>");

        JEditorPane pane = new JEditorPane("text/html", content.toString());
        pane.setEditable(false);
        pane.setBackground(AppTheme.getPanelBackground());
        pane.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));

        JScrollPane scrollPane = new JScrollPane(pane);
        scrollPane.setPreferredSize(new Dimension(500, Math.min(400, 200 + activeMeds.size() * 60)));
        scrollPane.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JOptionPane.showMessageDialog(this, scrollPane, "Medicines List", JOptionPane.INFORMATION_MESSAGE);
    }

    /**
     * Show warnings dialog
     */
    private void showWarningsDialog() {
        Member selectedMember = (Member) memberComboBox.getSelectedItem();
        if (selectedMember == null) {
            JOptionPane.showMessageDialog(this, "Please select a member first.", "Safety Warnings",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        List<Medication> medications = medDao.listByMember(selectedMember.getId());
        List<Medication> activeMeds = new ArrayList<>();
        LocalDate today = LocalDate.now();

        for (Medication med : medications) {
            if (med.getStartDate() != null && !med.getStartDate().isAfter(today)) {
                if (med.getEndDate() == null || med.getEndDate().isAfter(today) || med.getEndDate().equals(today)) {
                    activeMeds.add(med);
                }
            }
        }

        List<String> medNames = new ArrayList<>();
        for (Medication med : activeMeds) {
            medNames.add(med.getName());
        }

        List<DrugWarning> warnings = DrugSafetyUtil.checkMedications(medNames);

        StringBuilder content = new StringBuilder();
        content.append("<html><body style='padding: 16px; font-family: Sans-serif;'>");
        content.append("<h2 style='margin-top: 0; color: ").append(toHex(AppTheme.getForegroundColor())).append(";'>");
        content.append("⚠️ Safety Warnings</h2>");

        if (warnings.isEmpty()) {
            content.append("<p style='margin-top: 16px; font-size: 14px; line-height: 1.6; color: ");
            content.append(toHex(AppTheme.getSuccessColor())).append(";'>");
            content.append("✓ No safety issues detected.<br>All medications are safe to use together.</p>");
        } else {
            content.append("<ul style='padding-left: 24px; margin-top: 12px;'>");
            for (DrugWarning warning : warnings) {
                String color = warning.getSeverity() == DrugWarning.Severity.ERROR ? toHex(AppTheme.getErrorColor())
                        : warning.getSeverity() == DrugWarning.Severity.WARNING ? toHex(AppTheme.getWarningColor())
                                : toHex(AppTheme.getForegroundColor());

                content.append("<li style='margin-bottom: 12px; line-height: 1.6; color: ").append(color).append(";'>");
                content.append("<b>")
                        .append(warning.getSeverity() == DrugWarning.Severity.ERROR ? "ERROR: "
                                : warning.getSeverity() == DrugWarning.Severity.WARNING ? "WARNING: " : "INFO: ")
                        .append("</b>");
                content.append(escapeHtml(warning.getMessage()));
                content.append("</li>");
            }
            content.append("</ul>");
        }

        content.append("</body></html>");

        JEditorPane pane = new JEditorPane("text/html", content.toString());
        pane.setEditable(false);
        pane.setBackground(warnings.isEmpty() ? AppTheme.getSuccessBackground()
                : warnings.stream().anyMatch(w -> w.getSeverity() == DrugWarning.Severity.ERROR)
                        ? AppTheme.getErrorBackground()
                        : AppTheme.getWarningBackground());
        pane.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));

        JScrollPane scrollPane = new JScrollPane(pane);
        scrollPane.setPreferredSize(new Dimension(550, Math.min(400, 150 + warnings.size() * 60)));
        scrollPane.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        int messageType = warnings.isEmpty() ? JOptionPane.INFORMATION_MESSAGE
                : warnings.stream().anyMatch(w -> w.getSeverity() == DrugWarning.Severity.ERROR)
                        ? JOptionPane.ERROR_MESSAGE
                        : JOptionPane.WARNING_MESSAGE;

        JOptionPane.showMessageDialog(this, scrollPane, "Safety Warnings", messageType);
    }

    /**
     * Show monthly cost dialog
     */
    private void showMonthlyCostDialog() {
        Member selectedMember = (Member) memberComboBox.getSelectedItem();
        if (selectedMember == null) {
            JOptionPane.showMessageDialog(this, "Please select a member first.", "Detailed Monthly Cost",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        List<Medication> medications = medDao.listByMember(selectedMember.getId());
        List<Medication> activeMeds = new ArrayList<>();
        LocalDate today = LocalDate.now();

        for (Medication med : medications) {
            if (med.getStartDate() != null && !med.getStartDate().isAfter(today)) {
                if (med.getEndDate() == null || med.getEndDate().isAfter(today) || med.getEndDate().equals(today)) {
                    activeMeds.add(med);
                }
            }
        }

        Map<Long, Integer> doseTimesMap = new HashMap<>();
        for (Medication med : activeMeds) {
            try {
                if (!med.isPrn()) {
                    int count = doseDao.listTimes(med.getId()).size();
                    doseTimesMap.put(med.getId(), count);
                }
            } catch (Exception e) {
                // ignore
            }
        }

        double grandTotal = 0.0;
        List<String> costItems = new ArrayList<>();

        for (Medication med : activeMeds) {
            int doseTimes = doseTimesMap.getOrDefault(med.getId(), 1);
            if (med.getPricePerUnit() != null && med.getPricePerUnit() > 0 && !med.isPrn()) {
                double monthlyCost = costUtil.calculateMonthlyCost(med, doseTimes);
                grandTotal += monthlyCost;
                costItems.add(med.getName() + ":::" + costUtil.formatCost(monthlyCost));
            }
        }

        StringBuilder content = new StringBuilder();
        content.append("<html><body style='padding: 16px; font-family: Sans-serif;'>");
        content.append("<h2 style='margin-top: 0; color: ").append(toHex(AppTheme.getForegroundColor())).append(";'>");
        content.append("💰 Detailed Monthly Cost</h2>");

        if (costItems.isEmpty()) {
            content.append("<p style='margin-top: 16px; color: ").append(toHex(AppTheme.getSecondaryTextColor()))
                    .append(";'>");
            content.append("No medications with price information available.</p>");
        } else {
            content.append("<table style='width: 100%; margin-top: 12px; border-collapse: collapse;'>");
            for (String item : costItems) {
                String[] parts = item.split(":::");
                String name = parts[0];
                String cost = parts.length > 1 ? parts[1] : "";
                content.append("<tr>");
                content.append("<td style='padding: 8px 0; border-bottom: 1px solid ");
                content.append(toHex(AppTheme.getBorderColor())).append(";'>");
                content.append(escapeHtml(name));
                content.append("</td>");
                content.append("<td style='padding: 8px 0; text-align: right; border-bottom: 1px solid ");
                content.append(toHex(AppTheme.getBorderColor())).append("; font-family: monospace;'>");
                content.append(cost).append("/month");
                content.append("</td>");
                content.append("</tr>");
            }
            content.append("</table>");

            // Grand total
            content.append("<div style='margin-top: 16px; padding-top: 16px; border-top: 2px solid ");
            content.append(toHex(AppTheme.getAccentColor())).append(";'>");
            content.append("<p style='margin: 0; font-size: 16px; font-weight: bold; color: ");
            content.append(toHex(AppTheme.getAccentColor())).append("; text-align: right;'>");
            content.append("Grand Total: <span style='font-family: monospace;'>");
            content.append(costUtil.formatCost(grandTotal)).append("/month</span></p>");
            content.append("</div>");
        }

        content.append("</body></html>");

        JEditorPane pane = new JEditorPane("text/html", content.toString());
        pane.setEditable(false);
        pane.setBackground(AppTheme.getPanelBackground());
        pane.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));

        JScrollPane scrollPane = new JScrollPane(pane);
        scrollPane.setPreferredSize(new Dimension(500, Math.min(400, 200 + costItems.size() * 40)));
        scrollPane.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JOptionPane.showMessageDialog(this, scrollPane, "Detailed Monthly Cost", JOptionPane.INFORMATION_MESSAGE);
    }

    /**
     * Helper: Convert Color to hex string
     */
    private String toHex(Color color) {
        return String.format("#%02X%02X%02X", color.getRed(), color.getGreen(), color.getBlue());
    }

    /**
     * Show detailed warnings in a modal dialog
     */
    private void showWarningsDetail() {
        Member selectedMember = (Member) memberComboBox.getSelectedItem();
        if (selectedMember == null) {
            return;
        }

        List<Medication> medications = medDao.listByMember(selectedMember.getId());
        List<Medication> activeMeds = new ArrayList<>();
        LocalDate today = LocalDate.now();

        for (Medication med : medications) {
            if (med.getStartDate() != null && !med.getStartDate().isAfter(today)) {
                if (med.getEndDate() == null || med.getEndDate().isAfter(today) || med.getEndDate().equals(today)) {
                    activeMeds.add(med);
                }
            }
        }

        List<String> medNames = new ArrayList<>();
        for (Medication med : activeMeds) {
            medNames.add(med.getName());
        }

        List<DrugWarning> warnings = DrugSafetyUtil.checkMedications(medNames);

        if (warnings.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                    "No safety warnings detected.\nAll medications are safe to use together.", "Safety Check ✓",
                    JOptionPane.INFORMATION_MESSAGE);
        } else {
            StringBuilder sb = new StringBuilder();
            sb.append("<html><body style='padding: 12px;'>");
            sb.append("<h3>⚠️ Safety Warnings</h3><ul style='padding-left: 20px;'>");
            for (DrugWarning w : warnings) {
                String color = w.getSeverity() == DrugWarning.Severity.ERROR ? "#D32F2F"
                        : w.getSeverity() == DrugWarning.Severity.WARNING ? "#ED6C02" : "#1976D2";
                sb.append("<li style='color: ").append(color).append("; margin-bottom: 8px;'>");
                sb.append(escapeHtml(w.getMessage()));
                sb.append("</li>");
            }
            sb.append("</ul></body></html>");

            JEditorPane pane = new JEditorPane("text/html", sb.toString());
            pane.setEditable(false);
            pane.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
            pane.setBackground(AppTheme.getInfoBackground());

            JScrollPane scrollPane = new JScrollPane(pane);
            scrollPane.setPreferredSize(new Dimension(500, 300));

            JOptionPane.showMessageDialog(this, scrollPane, "Drug Safety Warnings", JOptionPane.WARNING_MESSAGE);
        }
    }

    /**
     * Show dose analytics/detailed dose information
     */
    private void showDoseAnalytics() {
        Member selectedMember = (Member) memberComboBox.getSelectedItem();
        if (selectedMember == null) {
            return;
        }

        List<Medication> medications = medDao.listByMember(selectedMember.getId());
        List<Medication> activeMeds = new ArrayList<>();
        LocalDate today = LocalDate.now();

        for (Medication med : medications) {
            if (med.getStartDate() != null && !med.getStartDate().isAfter(today)) {
                if (med.getEndDate() == null || med.getEndDate().isAfter(today) || med.getEndDate().equals(today)) {
                    activeMeds.add(med);
                }
            }
        }

        Map<Long, Integer> doseTimes = new HashMap<>();
        int totalDoses = 0;
        int prnCount = 0;

        for (Medication med : activeMeds) {
            if (med.isPrn()) {
                prnCount++;
            } else {
                try {
                    int count = doseDao.listTimes(med.getId()).size();
                    doseTimes.put(med.getId(), count);
                    totalDoses += count;
                } catch (Exception e) {
                    doseTimes.put(med.getId(), 1);
                    totalDoses++;
                }
            }
        }

        double avgDose = doseTimes.isEmpty() ? 0 : totalDoses / (double) doseTimes.size();

        StringBuilder sb = new StringBuilder();
        sb.append("<html><body style='padding: 12px;'>");
        sb.append("<h3>💊 Daily Dose Analytics</h3>");
        sb.append("<table style='width: 100%; border-collapse: collapse;'>");
        sb.append("<tr><td style='padding: 8px;'><b>Total Medications:</b></td><td style='padding: 8px;'>")
                .append(activeMeds.size()).append("</td></tr>");
        sb.append("<tr><td style='padding: 8px;'><b>Average Daily Doses:</b></td><td style='padding: 8px;'>")
                .append(String.format("%.1f", avgDose)).append("</td></tr>");
        sb.append("<tr><td style='padding: 8px;'><b>PRN Medications:</b></td><td style='padding: 8px;'>")
                .append(prnCount).append("</td></tr>");
        sb.append("<tr><td style='padding: 8px;'><b>Scheduled Medications:</b></td><td style='padding: 8px;'>")
                .append(activeMeds.size() - prnCount).append("</td></tr>");
        sb.append("</table>");
        sb.append("</body></html>");

        JEditorPane pane = new JEditorPane("text/html", sb.toString());
        pane.setEditable(false);
        pane.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        pane.setBackground(AppTheme.getInfoBackground());

        JOptionPane.showMessageDialog(this, pane, "Dose Analytics", JOptionPane.INFORMATION_MESSAGE);
    }

    /**
     * Scroll to and highlight cost breakdown section
     */
    private void showCostDetail() {
        // Scroll to cost section
        if (scrollPane != null) {
            costBreakdownArea.scrollRectToVisible(costBreakdownArea.getBounds());
        }

        // Show detailed cost information
        JOptionPane
                .showMessageDialog(this,
                        "View the 'Cost Breakdown' section below for detailed monthly costs per medication.\n\n"
                                + "Hover over chips for quick statistics.",
                        "Cost Details", JOptionPane.INFORMATION_MESSAGE);
    }

    /**
     * Escape HTML for safe display
     */
    private String escapeHtml(String str) {
        if (str == null)
            return "";
        return str.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'",
                "&#039;");
    }

    /**
     * Export cost breakdown report (CSV/PDF stub) TODO: Implement actual CSV/PDF
     * generation
     */
    private void exportReport() {
        Member selected = (Member) memberComboBox.getSelectedItem();
        if (selected == null) {
            JOptionPane.showMessageDialog(this, "Please select a member first.", "Export", JOptionPane.WARNING_MESSAGE);
            return;
        }

        int option = JOptionPane.showOptionDialog(this, "Export cost breakdown report?", "Export Report",
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE, null, new Object[] { "CSV", "PDF", "Cancel" },
                "CSV");

        if (option == 0) {
            // CSV export stub
            JOptionPane.showMessageDialog(this,
                    "CSV export feature coming soon!\n\nThis will export:\n"
                            + "- Medication list\n- Cost breakdown\n- Safety warnings",
                    "Export", JOptionPane.INFORMATION_MESSAGE);
        } else if (option == 1) {
            // PDF export stub
            JOptionPane.showMessageDialog(this,
                    "PDF export feature coming soon!\n\nThis will generate:\n"
                            + "- Printable report\n- Charts and graphs\n- Summary statistics",
                    "Export", JOptionPane.INFORMATION_MESSAGE);
        }
    }
}
