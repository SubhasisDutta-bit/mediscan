package com.mediscan.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingWorker;

import com.mediscan.dao.BmiRecordDAO;
import com.mediscan.dao.MemberDAO;
import com.mediscan.model.BmiRecord;
import com.mediscan.model.Member;
import com.mediscan.model.Principal;

    /**
     * Compact visual BMI graph for dashboard - shows latest BMI for each member
     * Uses vertical bar chart with large readable labels
     */
public class BmiCompactGraphCard extends JPanel {
    private static final long serialVersionUID = 1L;
    
    private final Principal principal;
    private final MemberDAO memberDao = new MemberDAO();
    private final BmiRecordDAO bmiDao = new BmiRecordDAO();
    
    private final GraphCanvas graphCanvas = new GraphCanvas();
    
    public BmiCompactGraphCard(Principal principal) {
        this.principal = principal;
        initComponents();
        refreshData();
    }
    
    private void initComponents() {
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createTitledBorder("BMI Overview"));
        
        // Use scrollable wrapper for many members
        JScrollPane scrollPane = new JScrollPane(graphCanvas);
        scrollPane.setBorder(null);
        // Only show horizontal scroll if needed (default behavior)
        
        // Chart dimensions to fill 80-90% of panel - similar to Issues timeline (420x200)
        graphCanvas.setMinimumSize(new Dimension(400, 180));
        graphCanvas.setPreferredSize(new Dimension(450, 220)); // Larger to fill panel better
        
        add(scrollPane, BorderLayout.CENTER);
    }
    
    private SwingWorker<Void, Void> currentLoader;
    
    public void refreshData() {
        graphCanvas.refreshData();
    }
    
    /**
     * Graph canvas that draws compact BMI visualization for all members
     */
    private class GraphCanvas extends JPanel {
        private final List<MemberBmiData> memberDataList = new ArrayList<>();
        
        void refreshData() {
            // Cancel any existing loader
            if (currentLoader != null && !currentLoader.isDone()) {
                currentLoader.cancel(true);
            }
            
            currentLoader = new SwingWorker<Void, Void>() {
                @Override
                protected Void doInBackground() throws Exception {
                    if (isCancelled()) return null;
                    
                    List<MemberBmiData> newDataList = new ArrayList<>();
                    
                    try {
                        List<Member> members = memberDao.listActiveMemByUserId(principal.getUserId());
                        
                        for (Member member : members) {
                            if (isCancelled()) return null;
                            
                            BmiRecord latestBmi = bmiDao.getLatestByMember(member.getId());
                            if (latestBmi != null) {
                                String memberName = (member.getFullName() != null && !member.getFullName().isBlank()) 
                                    ? member.getFullName() : "Member #" + member.getId();
                                newDataList.add(new MemberBmiData(memberName, latestBmi));
                            }
                        }
                        
                        // Store results for UI update
                        bmiData = newDataList;
                        
                    } catch (Exception e) {
                        System.err.println("Error loading BMI data: " + e.getMessage());
                    }
                    
                    return null;
                }
                
                @Override
                protected void done() {
                    if (isCancelled()) return;
                    
                    try {
                        get(); // Check for exceptions
                        
                        // Update UI on EDT
                        if (bmiData != null) {
                            memberDataList.clear();
                            memberDataList.addAll(bmiData);
                            repaint();
                        }
                    } catch (Exception e) {
                        System.err.println("Error updating BMI graph: " + e.getMessage());
                    }
                }
            };
            
            currentLoader.execute();
        }
        
        private List<MemberBmiData> bmiData;
        
        @Override
        protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            
            int w = getWidth();
            int h = getHeight();
            
            if (memberDataList.isEmpty()) {
                g.setColor(AppTheme.getSecondaryTextColor());
                g.setFont(g.getFont().deriveFont(Font.ITALIC, 12f));
                String msg = "No BMI data available";
                int sw = g.getFontMetrics().stringWidth(msg);
                g.drawString(msg, (w - sw) / 2, h / 2);
                g.dispose();
                return;
            }
            
            // Classic vertical bar chart layout - optimized spacing and bar sizing
            int memberCount = memberDataList.size();
            
            // Left padding: space for "BMI" label away from Y-axis labels
            int yAxisLabelWidth = 50; // Space for Y-axis labels (BMI values)
            int bmiLabelWidth = 35; // Space for "BMI" label
            int leftPad = yAxisLabelWidth + bmiLabelWidth; // Total left padding
            
            int rightPad = 10; // Minimal right padding
            int topPad = 5; // Minimal top gap - bars start right under title
            // Bottom padding only for labels - X-axis touches bottom border
            int labelAreaHeight = 50; // Space for member name + category below X-axis
            int bottomPad = labelAreaHeight;
            
            // Chart area - fills available space
            int chartAreaWidth = w - leftPad - rightPad;
            int chartAreaHeight = h - topPad - bottomPad;
            int chartX = leftPad;
            int chartY = topPad;
            
            // Minimal padding between y-axis and leftmost bar (2-5 pixels) - define early
            int leftBarPadding = 3; // 3px padding between y-axis and first bar
            
            // Calculate bar dimensions - optimized for member name visibility and label clarity
            // Bar width: sized to support full member name visibility
            int baseBarWidth = memberCount > 0 
                ? chartAreaWidth / memberCount 
                : 0;
            
            // Calculate bar width: ensure enough space for member names (test with average name width)
            g.setFont(g.getFont().deriveFont(11f)); // Member name font size
            FontMetrics testFm = g.getFontMetrics();
            int avgNameWidth = testFm.stringWidth("John Smith"); // Average name width for reference
            int minBarWidthForNames = Math.max(avgNameWidth, 40); // At least 40px or name width
            
            // Bar width: use 35-45% of space per member, but ensure minimum for names
            int barWidth = (int) (baseBarWidth * 0.40); // 40% for better visibility
            barWidth = Math.max(minBarWidthForNames, Math.min(70, barWidth)); // Clamp with minimum for names
            
            // Spacing between bars: 10-20px for clear separation
            int preferredSpacing = 15; // 15px spacing for good balance
            preferredSpacing = Math.max(10, Math.min(preferredSpacing, 20)); // Clamp to 10-20px
            
            // Calculate actual spacing based on available space
            int totalBarsWidth = memberCount * barWidth;
            int availableSpacing = chartAreaWidth - totalBarsWidth - leftBarPadding; // Account for left padding
            int spacing = memberCount > 1 ? availableSpacing / (memberCount - 1) : 0;
            // Use preferred spacing, but ensure minimum 10px
            spacing = Math.min(preferredSpacing, Math.max(10, spacing));
            
            // X-axis at bottom of chart area (touches bottom border)
            int xAxisY = chartY + chartAreaHeight;
            
            // Find BMI range for scaling
            double maxBmi = memberDataList.stream()
                .mapToDouble(d -> d.bmi.getBmi())
                .max()
                .orElse(35.0);
            double minBmi = 15.0; // Baseline (X-axis)
            double bmiRange = Math.max(5, maxBmi - minBmi);
            
            // Calculate starting X position - align bars leftward, close to y-axis
            int totalBarsAndSpacing = memberCount * barWidth + (memberCount - 1) * spacing;
            int chartStartX = chartX + leftBarPadding; // Bars start near y-axis
            
            // Draw clear bounding box/border for chart area - aligned with bars
            g.setColor(AppTheme.getBorderColor());
            g.setStroke(new java.awt.BasicStroke(1.5f));
            int borderX = chartStartX - 2; // Border around bars area (with small margin)
            int borderWidth = totalBarsAndSpacing + 4; // Border width includes padding
            g.drawRect(borderX, chartY - 1, borderWidth, chartAreaHeight + 2);
            
            // Draw Y-axis grid lines and labels - match actual bar heights
            g.setFont(g.getFont().deriveFont(10f));
            FontMetrics yFm = g.getFontMetrics();
            int numYGridLines = 5;
            for (int i = 0; i <= numYGridLines; i++) {
                double bmiValue = minBmi + (bmiRange * i / numYGridLines);
                int gridY = xAxisY - (int) ((chartAreaHeight * i) / numYGridLines);
                
                // Draw grid line across bars area
                g.setColor(AppTheme.getBorderColor());
                g.drawLine(chartStartX, gridY, chartStartX + totalBarsAndSpacing, gridY);
                
                // Draw Y-axis label (BMI value) - positioned away from chart
                g.setColor(AppTheme.getSecondaryTextColor());
                String label = String.format("%.1f", bmiValue);
                int labelWidth = yFm.stringWidth(label);
                g.drawString(label, chartX - 12 - labelWidth, gridY + yFm.getAscent() / 2);
            }
            
            // Draw X-axis line at bottom - extends across full bars area (touches border)
            g.setColor(AppTheme.getBorderColor());
            g.setStroke(new java.awt.BasicStroke(2f));
            int xAxisStartX = chartStartX;
            int xAxisEndX = chartStartX + totalBarsAndSpacing;
            g.drawLine(xAxisStartX, xAxisY, xAxisEndX, xAxisY);
            
            // Draw bars - each member gets one vertical bar
            for (int i = 0; i < memberDataList.size(); i++) {
                MemberBmiData data = memberDataList.get(i);
                int barX = chartStartX + i * (barWidth + spacing);
                
                // Calculate bar height based on BMI
                double bmiValue = data.bmi.getBmi();
                double normalized = (bmiValue - minBmi) / bmiRange; // Normalize to 0-1
                normalized = Math.max(0, Math.min(1, normalized)); // Clamp to 0-1
                
                int barPixelHeight = (int) (chartAreaHeight * normalized);
                int barTopY = xAxisY - barPixelHeight; // Bars extend upward from X-axis
                
                // Strong filled color based on BMI category
                Color barColor = getBmiCategoryColor(data.bmi.getBmiCategory());
                
                // Draw filled bar (solid color, no transparency)
                g.setColor(barColor);
                g.fillRect(barX, barTopY, barWidth, barPixelHeight);
                
                // Draw bar border (subtle, unified block look)
                g.setColor(barColor.darker());
                g.setStroke(new java.awt.BasicStroke(1f));
                g.drawRect(barX, barTopY, barWidth, barPixelHeight);
                
                // Draw BMI value centered inside bar (vertically and horizontally)
                g.setColor(Color.WHITE);
                g.setFont(g.getFont().deriveFont(Font.BOLD, 12f));
                String bmiText = String.format("%.1f", bmiValue);
                FontMetrics valueFm = g.getFontMetrics();
                int bmiTextWidth = valueFm.stringWidth(bmiText);
                // Center horizontally
                int bmiTextX = barX + (barWidth - bmiTextWidth) / 2;
                // Center vertically in bar (accounting for font metrics)
                int bmiTextY = barTopY + (barPixelHeight / 2) + (valueFm.getAscent() / 2 - valueFm.getDescent() / 2);
                
                // Only draw value if bar is tall enough (at least 20px height)
                if (barPixelHeight >= 20) {
                    g.drawString(bmiText, bmiTextX, bmiTextY);
                }
                
                // Draw member name below X-axis (centered under bar)
                g.setColor(Color.BLACK);
                g.setFont(g.getFont().deriveFont(Font.PLAIN, 11f));
                String name = data.memberName;
                FontMetrics nameFm = g.getFontMetrics();
                int maxNameWidth = barWidth - 2;
                if (nameFm.stringWidth(name) > maxNameWidth) {
                    // Truncate with ellipsis
                    while (nameFm.stringWidth(name + "...") > maxNameWidth && name.length() > 0) {
                        name = name.substring(0, name.length() - 1);
                    }
                    name = name + "...";
                }
                int nameTextWidth = nameFm.stringWidth(name);
                int nameTextX = barX + (barWidth - nameTextWidth) / 2;
                int nameTextY = xAxisY + nameFm.getAscent() + 4;
                g.drawString(name, nameTextX, nameTextY);
                
                // Draw category label below member name (using category color)
                g.setColor(barColor.darker());
                g.setFont(g.getFont().deriveFont(Font.BOLD, 9f));
                String category = data.bmi.getBmiCategory();
                FontMetrics catFm = g.getFontMetrics();
                int catTextWidth = catFm.stringWidth(category);
                int catTextX = barX + (barWidth - catTextWidth) / 2;
                int catTextY = nameTextY + catFm.getAscent() + 2;
                g.drawString(category, catTextX, catTextY);
            }
            
            // Draw Y-axis label (BMI) - positioned with padding away from Y-axis
            g.setColor(AppTheme.getSecondaryTextColor());
            g.setFont(g.getFont().deriveFont(Font.BOLD, 11f));
            String yLabel = "BMI";
            FontMetrics yLabelFm = g.getFontMetrics();
            // Position "BMI" label with padding away from Y-axis labels
            int yLabelX = yAxisLabelWidth / 2 - yLabelFm.stringWidth(yLabel) / 2;
            int yLabelY = chartY + chartAreaHeight / 2;
            g.drawString(yLabel, yLabelX, yLabelY);
            
            g.dispose();
        }
        
        private Color getBmiCategoryColor(String category) {
            switch (category) {
                case "Underweight": return AppTheme.INFO;
                case "Normal": return AppTheme.SUCCESS;
                case "Overweight": return AppTheme.WARNING;
                case "Obese": return AppTheme.DANGER;
                default: return Color.GRAY;
            }
        }
    }
    
    private static class MemberBmiData {
        final String memberName;
        final BmiRecord bmi;
        
        MemberBmiData(String memberName, BmiRecord bmi) {
            this.memberName = memberName;
            this.bmi = bmi;
        }
    }
}

