package com.mediscan.view;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.Dialog;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JToolTip;
import javax.swing.JWindow;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

import com.mediscan.dao.MedicationDAO;
import com.mediscan.dao.MedicationDoseTimeDAO;
import com.mediscan.dao.MemberDAO;
import com.mediscan.model.Medication;
import com.mediscan.model.Member;
import com.mediscan.util.MedicationCostUtil;

/**
 * Advanced interactive donut chart for medication costs breakdown by family member.
 * Features hover interactions, tooltips, animations, and theme-aware styling.
 */
public class MedicationCostsDonutChart extends JPanel {
    private static final long serialVersionUID = 1L;

    private final MedicationDAO medDao = new MedicationDAO();
    private final MedicationDoseTimeDAO doseDao = new MedicationDoseTimeDAO();
    private final MemberDAO memberDao = new MemberDAO();
    private final MedicationCostUtil costUtil = new MedicationCostUtil();
    
    private final String userId;
    
    // Chart data
    private final List<MemberCostData> memberCosts = new ArrayList<>();
    private double grandTotal = 0.0;
    
    // Chart dimensions
    private int centerX, centerY;
    private final int chartRadius = 130; // Slightly larger for more prominent segments
    private final int innerRadius = 50; // Smaller center = wider segments
    private int hoveredSegment = -1;
    
    // Professional, muted medical color palette
    // Flat, high-contrast colors for clarity - no gradients or shine effects
    private static final Color[] MEMBER_COLORS = {
        new Color(79, 143, 192),   // Soft Blue (#4F8FC0)
        new Color(129, 196, 183),  // Teal (#81C4B7)
        new Color(162, 158, 201),  // Mauve (#A29EC9)
        new Color(247, 157, 132),  // Soft Coral (#F79D84)
        new Color(246, 214, 173),  // Sand (#F6D6AD)
        new Color(124, 133, 140),  // Slate (#7C858C)
        new Color(156, 203, 134)   // Pale Green (#9CCB86)
    };
    
    /**
     * Generate a distinct, muted professional color for members beyond the base palette.
     * Uses HSL color space with moderate saturation for subtle, professional appearance.
     * Ensures clear visual separation while maintaining a clean, medical aesthetic.
     */
    private static Color generateDistinctColor(int index) {
        // Calculate hue based on golden ratio for maximum separation
        double goldenRatio = 0.618033988749895;
        double hue = (index * goldenRatio * 360) % 360;
        
        // Moderate saturation and lightness for muted, professional colors
        // Works well in both light and dark modes without being too vibrant
        double saturation = 0.45;  // Moderate saturation for muted appearance
        double lightness = 0.55;   // Medium lightness for professional look
        
        // Convert HSL to RGB
        Color baseColor = hslToRgb(hue / 360.0, saturation, lightness);
        
        // Ensure colors are visible but not too bright
        int r = baseColor.getRed();
        int g = baseColor.getGreen();
        int b = baseColor.getBlue();
        
        // Adjust to professional range (not too dark, not too bright)
        int avg = (r + g + b) / 3;
        if (avg < 90) {
            int boost = 90 - avg;
            r = Math.min(200, r + boost);
            g = Math.min(200, g + boost);
            b = Math.min(200, b + boost);
        } else if (avg > 210) {
            int reduce = avg - 210;
            r = Math.max(100, r - reduce);
            g = Math.max(100, g - reduce);
            b = Math.max(100, b - reduce);
        }
        
        return new Color(r, g, b);
    }
    
    /**
     * Convert HSL color to RGB Color object
     */
    private static Color hslToRgb(double h, double s, double l) {
        double r, g, b;
        
        if (s == 0) {
            r = g = b = l; // achromatic
        } else {
            double q = l < 0.5 ? l * (1 + s) : l + s - l * s;
            double p = 2 * l - q;
            r = hueToRgb(p, q, h + 1.0/3);
            g = hueToRgb(p, q, h);
            b = hueToRgb(p, q, h - 1.0/3);
        }
        
        return new Color(
            (int) Math.round(r * 255),
            (int) Math.round(g * 255),
            (int) Math.round(b * 255)
        );
    }
    
    private static double hueToRgb(double p, double q, double t) {
        if (t < 0) t += 1;
        if (t > 1) t -= 1;
        if (t < 1.0/6) return p + (q - p) * 6 * t;
        if (t < 1.0/2) return q;
        if (t < 2.0/3) return p + (q - p) * (2.0/3 - t) * 6;
        return p;
    }
    
    /**
     * Get color for a member by index, generating distinct colors if needed
     */
    private static Color getMemberColor(int index) {
        if (index < MEMBER_COLORS.length) {
            return MEMBER_COLORS[index];
        } else {
            return generateDistinctColor(index);
        }
    }
    
    // Animation
    private javax.swing.Timer hoverTimer;
    private float hoverAnimation = 0f;
    private int selectedSegment = -1;
    
    // Tooltip (hover)
    private JToolTip tooltip;
    private JWindow tooltipWindow;
    
    public MedicationCostsDonutChart(String userId) {
        this.userId = userId;
        setPreferredSize(new Dimension(650, 1050)); // Larger to accommodate member details card with total
        setMinimumSize(new Dimension(500, 700)); // Responsive minimum
        setBorder(BorderFactory.createTitledBorder("💰 Medication Costs Breakdown"));
        setOpaque(false);
        
        setupMouseHandlers();
        // setupTooltip is deferred to addNotify() so getWindowAncestor is non-null
        
        loadData();
    }
    
    @Override
    public void addNotify() {
        super.addNotify();
        // Deferred: now the component is in the UI tree so getWindowAncestor works
        if (tooltipWindow == null) {
            setupTooltip();
        }
    }

    private void setupMouseHandlers() {
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                // Check if click is on legend item first
                int legendSegment = getLegendSegmentAt(e.getPoint());
                if (legendSegment >= 0 && legendSegment < memberCosts.size()) {
                    selectedSegment = legendSegment;
                    repaint();
                    return;
                }
                
                // Check if click is on chart segment
                int segment = getSegmentAt(e.getPoint());
                if (segment >= 0) {
                    selectedSegment = segment;
                    repaint();
                } else {
                    // Click outside chart/legend — deselect
                    selectedSegment = -1;
                    repaint();
                }
            }
            
            @Override
            public void mouseExited(MouseEvent e) {
                // Only clear hover, keep selection if clicked
                hoveredSegment = -1;
                repaint();
            }
        });
        
        addMouseMotionListener(new MouseMotionAdapter() {
            private javax.swing.Timer throttleTimer;
            private java.awt.Point lastMousePoint;
            
            @Override
            public void mouseMoved(MouseEvent e) {
                lastMousePoint = e.getPoint();
                
                // Throttle mouse motion events - only process every 50ms
                if (throttleTimer != null && throttleTimer.isRunning()) {
                    return;
                }
                
                throttleTimer = new javax.swing.Timer(50, evt -> {
                    throttleTimer.stop();
                    processMouseMove(lastMousePoint);
                });
                throttleTimer.setRepeats(false);
                throttleTimer.start();
            }
            
            private void processMouseMove(java.awt.Point point) {
                int segment = getSegmentAt(point);
                if (segment != hoveredSegment) {
                    hoveredSegment = segment;
                    if (segment >= 0) {
                        startHoverAnimation();
                        // Show hover tooltip only if no segment is selected
                        if (selectedSegment < 0) {
                            showTooltip(segment, point);
                        }
                    } else {
                        // Also check legend hover
                        int legendSegment = getLegendSegmentAt(point);
                        if (legendSegment >= 0 && selectedSegment < 0) {
                            hoveredSegment = legendSegment; // Visual feedback on legend hover
                        } else {
                            hoveredSegment = -1;
                        }
                        
                        // Hide hover tooltip if segment is not selected
                        if (selectedSegment < 0) {
                            hideTooltip();
                        }
                    }
                    // Repaint only affected region
                    repaint(getBounds());
                } else if (segment >= 0 && selectedSegment < 0) {
                    updateTooltipPosition(point);
                }
            }
        });
    }
    
    private void setupTooltip() {
        tooltip = new JToolTip();
        tooltip.setBackground(AppTheme.getCardBackground());
        tooltip.setForeground(AppTheme.getForegroundColor());
        
        // Premium styling: rounded corners, shadow effect via compound border
        tooltip.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(AppTheme.getBorderColor(), 1),
                BorderFactory.createEmptyBorder(16, 18, 16, 18)
            ),
            BorderFactory.createEmptyBorder(0, 0, 0, 0)
        ));
        
        tooltipWindow = new JWindow((Frame) SwingUtilities.getWindowAncestor(this));
        tooltipWindow.setFocusableWindowState(false);
        tooltipWindow.setBackground(new Color(0, 0, 0, 0));
        
        // Enable opacity for fade animations
        if (tooltipWindow.isDisplayable() && GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getDefaultScreenDevice().getDefaultConfiguration()
                .getBufferCapabilities().isPageFlipping()) {
            try {
                tooltipWindow.setOpacity(0.0f); // Start transparent for fade-in
            } catch (Exception e) {
                // Fallback if opacity not supported
            }
        }
        
    }
    
    private void startHoverAnimation() {
        if (hoverTimer != null && hoverTimer.isRunning()) {
            hoverTimer.stop();
        }
        hoverAnimation = 0f;
        hoverTimer = new javax.swing.Timer(32, e -> { // Slower: 32ms = ~30fps instead of 60fps
            hoverAnimation = Math.min(1f, hoverAnimation + 0.1f); // Faster increment, fewer frames
            // Repaint only chart region, not entire component
            java.awt.Rectangle chartBounds = new java.awt.Rectangle(
                centerX - chartRadius - 20, centerY - chartRadius - 20,
                chartRadius * 2 + 40, chartRadius * 2 + 40
            );
            repaint(chartBounds);
            if (hoverAnimation >= 1f) {
                hoverTimer.stop();
            }
        });
        hoverTimer.start();
    }
    
    private int getSegmentAt(Point2D point) {
        if (memberCosts.isEmpty() || grandTotal <= 0) return -1;
        
        double dx = point.getX() - centerX;
        double dy = point.getY() - centerY;
        double dist = Math.sqrt(dx * dx + dy * dy);
        
        // Check if point is within donut ring
        if (dist < innerRadius || dist > chartRadius) {
            return -1;
        }
        
        // Convert mouse position to Java2D angle convention:
        // Java2D: 0° = east (3 o'clock), counter-clockwise positive
        // atan2 returns: 0° = east, positive = counter-clockwise (screen Y is inverted)
        double clickAngle = Math.toDegrees(Math.atan2(-dy, dx)); // negate dy for screen coords
        if (clickAngle < 0) clickAngle += 360;
        
        // Paint loop starts at 90° and subtracts (moves clockwise)
        // So segment i spans from segStart down to segStart - segmentAngle
        double segStart = 90; // matches paintComponent
        for (int i = 0; i < memberCosts.size(); i++) {
            double segmentAngle = (memberCosts.get(i).cost / grandTotal) * 360;
            double segEnd = segStart - segmentAngle;
            
            // Normalize the click angle into the segment's range
            // Handle wrap-around (e.g., segment crossing 0°/360° boundary)
            double normClick = clickAngle;
            if (segEnd < 0) {
                // Segment wraps around 0°
                if (normClick < segStart && normClick >= 0) {
                    normClick += 360;
                }
                if (normClick <= segStart + 360 && normClick >= segEnd + 360) {
                    return i;
                }
            }
            
            if (normClick <= segStart && normClick > segEnd) {
                return i;
            }
            
            segStart = segEnd;
        }
        
        return -1;
    }
    
    /**
     * Get legend segment index at given point (for clickable legend)
     * Uses same spacing calculation as drawLegend for consistency
     */
    private int getLegendSegmentAt(Point2D point) {
        if (memberCosts.isEmpty()) return -1;
        
        int width = getWidth();
        int legendStartY = centerY + chartRadius + 45;
        int legendItemHeight = 35;
        int padding = 20;
        int totalItems = memberCosts.size();
        int availableWidth = width - (padding * 2);
        
        // Same spacing calculation as drawLegend
        int minSpacing = 12;
        int totalSpacingNeeded = (totalItems - 1) * minSpacing;
        int itemWidth = totalItems > 0 ? (availableWidth - totalSpacingNeeded) / totalItems : availableWidth;
        int spacing = totalItems > 1 ? minSpacing : 0;
        int currentX = padding;
        
        for (int i = 0; i < memberCosts.size(); i++) {
            int x = currentX;
            int y = legendStartY;
            Rectangle clickArea = new Rectangle(x - 3, y - 3, itemWidth + 6, legendItemHeight + 6);
            
            if (clickArea.contains(point.getX(), point.getY())) {
                return i;
            }
            
            currentX += itemWidth + spacing;
        }
        
        return -1;
    }
    
    private void showTooltip(int segment, Point2D mousePoint) {
        if (segment < 0 || segment >= memberCosts.size()) return;
        
        MemberCostData data = memberCosts.get(segment);
        
        StringBuilder html = new StringBuilder();
        html.append("<html><body style='font-family: Sans-serif; padding: 0; margin: 0; background: transparent;'>");
        
        // Premium card styling with subtle gradient effect
        html.append("<div style='background: linear-gradient(to bottom, ");
        html.append(toHex(AppTheme.getCardBackground())).append(", ");
        html.append(toHex(AppTheme.getCardBackground().darker())).append("); ");
        html.append("padding: 16px; border-radius: 12px; box-shadow: 0 4px 12px rgba(0,0,0,0.15);'>");
        
        // Member name (prominently styled to match legend)
        html.append("<div style='font-size: 18px; font-weight: bold; color: ");
        html.append(toHex(AppTheme.getForegroundColor())).append("; margin-bottom: 10px; ");
        html.append("display: flex; align-items: center;'>");
        html.append("<span style='width: 20px; height: 20px; background-color: ");
        html.append(toHex(data.color)).append("; border-radius: 50%; margin-right: 8px; display: inline-block;'></span>");
        html.append(escapeHtml(data.memberName));
        html.append("</div>");
        
        // Total cost (large and bold)
        html.append("<div style='font-size: 22px; font-weight: bold; color: ");
        html.append(toHex(data.color.darker())).append("; margin-bottom: 14px; padding-bottom: 10px; ");
        html.append("border-bottom: 1px solid ").append(toHex(AppTheme.getBorderColor())).append(";'>");
        html.append(costUtil.formatCost(data.cost)).append("<span style='font-size: 14px; color: ");
        html.append(toHex(AppTheme.getSecondaryTextColor())).append(";'> /month</span>");
        html.append("</div>");
        
        // Medications list (vertical, clear, smaller text)
        if (!data.medications.isEmpty()) {
            html.append("<div style='font-size: 11px; color: ");
            html.append(toHex(AppTheme.getSecondaryTextColor())).append("; margin-top: 8px;'>");
            html.append("<div style='font-weight: bold; margin-bottom: 6px; font-size: 12px;'>Medications:</div>");
            for (MedicationCost medCost : data.medications) {
                html.append("<div style='margin-bottom: 6px; padding: 4px 0; display: flex; justify-content: space-between;'>");
                html.append("<span>").append(escapeHtml(medCost.name)).append("</span>");
                html.append("<span style='font-weight: bold; color: ");
                html.append(toHex(data.color)).append("; margin-left: 12px;'>");
                html.append(costUtil.formatCost(medCost.monthlyCost)).append("</span>");
                html.append("</div>");
            }
            html.append("</div>");
        }
        
        html.append("</div></body></html>");
        
        JLabel label = new JLabel(html.toString());
        label.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 0));
        tooltip.setTipText(null);
        tooltip.removeAll();
        tooltip.add(label);
        
        // Position tooltip outside the chart area, near the segment but not inside donut
        Point location = getLocationOnScreen();
        
        // Position to the right of chart, or to the left if on right edge
        int tooltipX, tooltipY;
        if (location.x + (int)mousePoint.getX() < centerX) {
            // Left side - show tooltip to the left
            tooltipX = location.x + (int)mousePoint.getX() - 250; // Tooltip width ~240px
        } else {
            // Right side - show tooltip to the right
            tooltipX = location.x + (int)mousePoint.getX() + 25;
        }
        tooltipY = location.y + (int)mousePoint.getY() - 60;
        
        // Ensure tooltip doesn't go off-screen
        if (tooltipX < location.x + 10) tooltipX = location.x + 10;
        if (tooltipY < location.y + 10) tooltipY = location.y + 10;
        
        tooltipWindow.getContentPane().removeAll();
        tooltipWindow.getContentPane().add(tooltip);
        tooltipWindow.pack();
        tooltipWindow.setLocation(tooltipX, tooltipY);
        
        // Fade-in animation
        tooltipWindow.setVisible(true);
        animateTooltipFadeIn();
    }
    
    private void animateTooltipFadeIn() {
        if (tooltipWindow == null || !tooltipWindow.isVisible()) return;
        
        try {
            javax.swing.Timer fadeTimer = new javax.swing.Timer(16, null);
            final float[] opacity = {0.0f};
            fadeTimer.addActionListener(e -> {
                opacity[0] = Math.min(1.0f, opacity[0] + 0.1f);
                try {
                    tooltipWindow.setOpacity(opacity[0]);
                } catch (Exception ex) {
                    // Fallback if opacity not supported
                }
                if (opacity[0] >= 1.0f) {
                    fadeTimer.stop();
                }
            });
            fadeTimer.start();
        } catch (Exception e) {
            // Fallback if animation not supported
        }
    }
    
    private void updateTooltipPosition(Point2D mousePoint) {
        if (tooltipWindow.isVisible()) {
            Point location = getLocationOnScreen();
            int tooltipX = location.x + (int)mousePoint.getX() + 20;
            int tooltipY = location.y + (int)mousePoint.getY() - 50;
            tooltipWindow.setLocation(tooltipX, tooltipY);
        }
    }
    
    private void hideTooltip() {
        tooltipWindow.setVisible(false);
    }
    

    
    /**
     * Draw member details card below the legend when a member is selected
     * Now includes member name prominently at the top and supports scrolling
     */
    private void drawMemberDetailsCard(Graphics2D g2, int width) {
        if (selectedSegment < 0 || selectedSegment >= memberCosts.size()) return;
        
        MemberCostData data = memberCosts.get(selectedSegment);
        
        // Calculate card position - below legend
        int legendStartY = centerY + chartRadius + 45;
        int legendItemHeight = 40;
        int cardStartY = legendStartY + legendItemHeight + 25; // Below legend with spacing
        int padding = 20;
        int cardWidth = width - (padding * 2);
        int cardPadding = 20;
        int cardInnerWidth = cardWidth - (cardPadding * 2);
        
        // Calculate card height based on content
        int lineHeight = 24;
        int memberNameHeight = 35; // Space for member name header
        int medicationHeight;
        int maxVisibleMedications = 8; // Show max 8 medications, rest scrollable
        if (data.medications.isEmpty()) {
            medicationHeight = 30; // Space for "No medicines assigned" message
        } else {
            medicationHeight = Math.min(data.medications.size(), maxVisibleMedications) * lineHeight;
        }
        int separatorHeight = 15;
        int totalHeight = 35; // Increased space for total text
        int cardHeight = memberNameHeight + medicationHeight + separatorHeight + totalHeight + (cardPadding * 2) + 25;
        
        // Theme-aware background color
        boolean isDark = AppTheme.isDarkMode();
        Color cardBg = isDark ? new Color(35, 39, 45) : new Color(250, 250, 250); // #23272D for dark, #FAFAFA for light
        
        // Draw card shadow (more visible in light mode)
        int shadowAlpha = isDark ? 40 : 20;
        g2.setColor(new Color(0, 0, 0, shadowAlpha));
        g2.fillRoundRect(padding + 2, cardStartY + 2, cardWidth, cardHeight, 12, 12);
        
        // Draw card background
        g2.setColor(cardBg);
        g2.fillRoundRect(padding, cardStartY, cardWidth, cardHeight, 12, 12);
        
        // Draw card border with theme-aware color
        Color borderColor = isDark ? new Color(255, 255, 255, 100) : new Color(0, 0, 0, 80); // Semi-transparent
        g2.setColor(borderColor);
        g2.setStroke(new BasicStroke(2f));
        g2.drawRoundRect(padding, cardStartY, cardWidth, cardHeight, 12, 12);
        
        // Draw accent border using member's color (subtle)
        g2.setColor(new Color(data.color.getRed(), data.color.getGreen(), data.color.getBlue(), isDark ? 150 : 100));
        g2.setStroke(new BasicStroke(3f));
        g2.drawRoundRect(padding, cardStartY, cardWidth, cardHeight, 12, 12);
        
        int currentX = padding + cardPadding;
        int currentY = cardStartY + cardPadding;
        
        // DRAW MEMBER NAME AT TOP - Most prominent element, large and bold
        g2.setColor(AppTheme.getForegroundColor());
        g2.setFont(g2.getFont().deriveFont(Font.BOLD, 20f)); // Larger, more prominent
        FontMetrics nameFm = g2.getFontMetrics();
        String memberLabel = "For: " + data.memberName; // "For: [Name]" format
        // Ensure name doesn't clip - truncate if necessary but preserve "For: " prefix
        String displayName = memberLabel;
        int maxWidth = cardInnerWidth - 10;
        if (nameFm.stringWidth(displayName) > maxWidth) {
            String prefix = "For: ";
            String namePart = data.memberName;
            // Truncate only the name part, keep "For: " visible
            while (nameFm.stringWidth(prefix + namePart + "...") > maxWidth && namePart.length() > 1) {
                namePart = namePart.substring(0, namePart.length() - 1);
            }
            displayName = prefix + namePart + "...";
        }
        // Draw member name with proper positioning
        int nameY = currentY + nameFm.getAscent();
        g2.drawString(displayName, currentX, nameY);
        currentY += memberNameHeight;
        
        // Draw medications list (clean, aligned format)
        if (data.medications.isEmpty()) {
            // Show "No medicines assigned" message
            g2.setColor(AppTheme.getSecondaryTextColor());
            g2.setFont(g2.getFont().deriveFont(Font.PLAIN, 14f));
            FontMetrics msgFm = g2.getFontMetrics();
            String noMedsMsg = "No medicines assigned.";
            int msgWidth = msgFm.stringWidth(noMedsMsg);
            g2.drawString(noMedsMsg, currentX + (cardInnerWidth - msgWidth) / 2, currentY);
            currentY += lineHeight;
        } else {
            g2.setFont(g2.getFont().deriveFont(Font.PLAIN, 14f));
            FontMetrics medFm = g2.getFontMetrics();
            
            // Fixed position for price column (right-aligned)
            int priceColumnWidth = 150; // Fixed width for price column
            int priceStartX = currentX + cardInnerWidth - priceColumnWidth;
            
            // Only display visible medications (scrolling will be handled by component layout if needed)
            int visibleCount = Math.min(data.medications.size(), maxVisibleMedications);
            for (int i = 0; i < visibleCount; i++) {
                MedicationCost medCost = data.medications.get(i);
                
                // Medicine name (left aligned) - ensure no clipping
                g2.setColor(AppTheme.getForegroundColor());
                String medName = medCost.name;
                
                // Calculate available space for medicine name
                int separatorWidth = medFm.stringWidth(" — ");
                int maxNameWidth = priceStartX - currentX - separatorWidth - 15;
                
                // Only truncate if absolutely necessary, preserve as much name as possible
                if (medFm.stringWidth(medName) > maxNameWidth) {
                    while (medFm.stringWidth(medName + "...") > maxNameWidth && medName.length() > 3) {
                        medName = medName.substring(0, medName.length() - 1);
                    }
                    medName = medName + "...";
                }
                
                int nameWidth = medFm.stringWidth(medName);
                g2.drawString(medName, currentX, currentY);
                
                // Separator
                g2.setColor(AppTheme.getSecondaryTextColor());
                int separatorX = currentX + nameWidth;
                g2.drawString(" — ", separatorX, currentY);
                
                // Cost (aligned in price column, with /month)
                g2.setColor(new Color(data.color.getRed(), data.color.getGreen(), data.color.getBlue(), 255));
                g2.setFont(g2.getFont().deriveFont(Font.BOLD, 14f));
                FontMetrics priceFm = g2.getFontMetrics();
                String costText = costUtil.formatCost(medCost.monthlyCost) + "/month";
                int priceWidth = priceFm.stringWidth(costText);
                // Right-align within price column - ensure no clipping
                int priceX = priceStartX + priceColumnWidth - priceWidth;
                if (priceX >= separatorX + medFm.stringWidth(" — ")) {
                    g2.drawString(costText, priceX, currentY);
                }
                
                // Reset font for next iteration
                g2.setFont(g2.getFont().deriveFont(Font.PLAIN, 14f));
                
                currentY += lineHeight;
            }
            
            // Show scroll indicator if there are more medications
            if (data.medications.size() > maxVisibleMedications) {
                g2.setColor(AppTheme.getSecondaryTextColor());
                g2.setFont(g2.getFont().deriveFont(Font.ITALIC, 12f));
                String moreMsg = "... and " + (data.medications.size() - maxVisibleMedications) + " more";
                g2.drawString(moreMsg, currentX, currentY);
                currentY += lineHeight;
            }
        }
        
        // Draw separator line (always show, even when no medicines)
        currentY += 10;
        g2.setColor(data.color);
        g2.setStroke(new BasicStroke(2f));
        g2.drawLine(currentX, currentY, currentX + cardInnerWidth, currentY);
        
        // Calculate total from medication list (always calculate by adding all displayed medicine prices)
        double calculatedTotal = 0.0;
        for (MedicationCost medCost : data.medications) {
            calculatedTotal += medCost.monthlyCost;
        }
        
        // Ensure total matches data.cost (recalculate if needed for accuracy)
        // Use calculatedTotal which is the sum of all displayed medications
        double finalTotal = calculatedTotal;
        
        // Draw total medication bill (ALWAYS show, summing all medicine prices) - Below separator line
        currentY += 20;
        g2.setColor(AppTheme.getForegroundColor());
        g2.setFont(g2.getFont().deriveFont(Font.BOLD, 17f)); // Slightly larger for visibility
        FontMetrics totalFm = g2.getFontMetrics();
        String totalText = "Total medication bill: " + costUtil.formatCost(finalTotal) + "/month";
        int totalWidth = totalFm.stringWidth(totalText);
        // Draw with shadow for better visibility
        g2.setColor(new Color(0, 0, 0, 40));
        g2.drawString(totalText, currentX + cardInnerWidth - totalWidth + 1, currentY + 1);
        g2.setColor(AppTheme.getForegroundColor());
        g2.drawString(totalText, currentX + cardInnerWidth - totalWidth, currentY);
    }
    
    private SwingWorker<Void, Void> currentLoader;
    
    public void reload() {
        loadData();
    }
    
    private void loadData() {
        // Cancel any existing loader
        if (currentLoader != null && !currentLoader.isDone()) {
            currentLoader.cancel(true);
        }
        
        currentLoader = new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                if (isCancelled()) return null;
                
                List<MemberCostData> newMemberCosts = new ArrayList<>();
                double newGrandTotal = 0.0;
                
                if (userId == null) return null;
                
                try {
                    List<Member> members = memberDao.listActiveMemByUserId(userId);
                    LocalDate today = LocalDate.now();
                    
                    for (int i = 0; i < members.size(); i++) {
                        if (isCancelled()) return null;
                        
                        Member member = members.get(i);
                        if (member.getId() == null) continue;
                        
                        List<Medication> medications = medDao.listByMember(member.getId());
                        double memberTotal = 0.0;
                        List<MedicationCost> medCosts = new ArrayList<>();
                        
                        for (Medication med : medications) {
                            if (isCancelled()) return null;
                            
                            // Filter active medications
                            if (med.getStartDate() != null && med.getStartDate().isAfter(today)) continue;
                            if (med.getEndDate() != null && med.getEndDate().isBefore(today)) continue;
                            
                            if (med.getPricePerUnit() != null && med.getPricePerUnit() > 0 && !med.isPrn()) {
                                try {
                                    int doseTimes = doseDao.listTimes(med.getId()).size();
                                    if (doseTimes == 0) doseTimes = 1;
                                    
                                    double monthlyCost = costUtil.calculateMonthlyCost(med, doseTimes);
                                    memberTotal += monthlyCost;
                                    medCosts.add(new MedicationCost(med.getName(), monthlyCost));
                                } catch (Exception e) {
                                    // Ignore
                                }
                            }
                        }
                        
                // Always include all members, even if they have no medications or zero cost
                String memberName = member.getFullName() != null && !member.getFullName().isEmpty() 
                    ? member.getFullName() 
                    : ("Member #" + member.getId());
                Color memberColor = getMemberColor(i);
                newMemberCosts.add(new MemberCostData(memberName, memberTotal, memberColor, medCosts));
                        newGrandTotal += memberTotal;
                    }
                    
                    // If only one member, fill entire donut
                    if (newMemberCosts.size() == 1 && newGrandTotal > 0) {
                        newMemberCosts.get(0).cost = newGrandTotal;
                    }
                    
                    // Store results for UI update
                    chartData = new ChartData(newMemberCosts, newGrandTotal);
                    
                } catch (Exception e) {
                    System.err.println("Error loading medication costs: " + e.getMessage());
                }
                
                return null;
            }
            
            @Override
            protected void done() {
                if (isCancelled()) return;
                
                try {
                    get(); // Check for exceptions
                    
                    // Update UI on EDT
                    if (chartData != null) {
                        memberCosts.clear();
                        memberCosts.addAll(chartData.memberCosts);
                        grandTotal = chartData.grandTotal;
                        repaint();
                    }
                } catch (Exception e) {
                    System.err.println("Error updating medication costs chart: " + e.getMessage());
                }
            }
        };
        
        currentLoader.execute();
    }
    
    private ChartData chartData;
    private static class ChartData {
        final List<MemberCostData> memberCosts;
        final double grandTotal;
        
        ChartData(List<MemberCostData> memberCosts, double grandTotal) {
            this.memberCosts = memberCosts;
            this.grandTotal = grandTotal;
        }
    }
    
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        
        // Detect theme for consistent appearance
        boolean isDark = AppTheme.isDarkMode();
        
        int width = getWidth();
        int height = getHeight();
        
        // Calculate chart center (accounting for title area, total cost above, and legend space)
        centerX = width / 2;
        centerY = height / 2 - 20; // Offset for legend
        
        // Draw background
        g2.setColor(AppTheme.getPanelBackground());
        g2.fillRect(0, 0, width, height);
        
        if (memberCosts.isEmpty() || grandTotal == 0) {
            // No data message
            g2.setColor(AppTheme.getSecondaryTextColor());
            g2.setFont(g2.getFont().deriveFont(Font.PLAIN, 14f));
            FontMetrics fm = g2.getFontMetrics();
            String message = "No medication cost data available for this period";
            int textWidth = fm.stringWidth(message);
            g2.drawString(message, (width - textWidth) / 2, centerY);
            g2.dispose();
            return;
        }
        
        // Draw donut chart
        double currentAngle = 90; // Start at top
        
        for (int i = 0; i < memberCosts.size(); i++) {
            MemberCostData data = memberCosts.get(i);
            double segmentAngle = (data.cost / grandTotal) * 360;
            
            // Calculate bounds
            int x = centerX - chartRadius;
            int y = centerY - chartRadius;
            int size = chartRadius * 2;
            
            // Create arc for outer ring
            Arc2D.Double outerArc = new Arc2D.Double(x, y, size, size, 
                currentAngle, -segmentAngle, Arc2D.PIE);
            
            // Create arc for inner ring (to create donut hole)
            int innerSize = innerRadius * 2;
            int innerX = centerX - innerRadius;
            int innerY = centerY - innerRadius;
            
            // Determine if this segment is hovered or selected
            boolean isHovered = (hoveredSegment == i);
            boolean isSelected = (selectedSegment == i);
            
            // Use flat solid color - no gradients or shine effects
            Color baseColor = data.color;
            
            // Visual highlight when selected (pop-out effect)
            if (isSelected) {
                // More prominent brightness boost for selected segment
                float brightnessBoost = 0.20f; // Noticeable but professional
                baseColor = new Color(
                    Math.min(255, (int)(baseColor.getRed() + brightnessBoost * (255 - baseColor.getRed()))),
                    Math.min(255, (int)(baseColor.getGreen() + brightnessBoost * (255 - baseColor.getGreen()))),
                    Math.min(255, (int)(baseColor.getBlue() + brightnessBoost * (255 - baseColor.getBlue())))
                );
            } else if (isHovered) {
                // Subtle brightness adjustment on hover
                float brightnessBoost = 0.10f; // Subtle brightness boost only
                baseColor = new Color(
                    Math.min(255, (int)(baseColor.getRed() + brightnessBoost * (255 - baseColor.getRed()))),
                    Math.min(255, (int)(baseColor.getGreen() + brightnessBoost * (255 - baseColor.getGreen()))),
                    Math.min(255, (int)(baseColor.getBlue() + brightnessBoost * (255 - baseColor.getBlue())))
                );
            }
            
            // Draw segment with flat solid color - no gradients
            g2.setColor(baseColor);
            g2.fill(outerArc);
            
            // Draw clean border for visual separation
            Color borderColor = isDark 
                ? new Color(200, 200, 200, 180)  // Light border for dark mode
                : new Color(100, 100, 100, 180);  // Dark border for light mode
            
            g2.setColor(borderColor);
            g2.setStroke(new BasicStroke(isSelected ? 3f : 2f)); // Thicker border when selected
            g2.draw(outerArc);
            
            // Enhanced selection indicator - bold border for selected segment
            if (isSelected) {
                // Additional highlight border to make selection very clear
                g2.setColor(new Color(255, 255, 255, isDark ? 180 : 150));
                g2.setStroke(new BasicStroke(4f));
                g2.draw(outerArc);
            }
            
            // Create clean white center (donut hole) - minimal, professional
            g2.setComposite(AlphaComposite.SrcOver);
            Color centerColor;
            if (isDark) {
                centerColor = new Color(22, 22, 22); // Solid black (#161616) for dark mode
            } else {
                centerColor = Color.WHITE; // Pure white (#FFFFFF) for light mode
            }
            g2.setColor(centerColor);
            g2.fill(new Ellipse2D.Double(innerX, innerY, innerSize, innerSize));
            
            // Minimal inner border - clean separation only
            Color innerBorderColor = isDark 
                ? new Color(180, 180, 180, 120) 
                : new Color(200, 200, 200);
            g2.setColor(innerBorderColor);
            g2.setStroke(new BasicStroke(2f));
            g2.draw(new Ellipse2D.Double(innerX - 1, innerY - 1, innerSize + 2, innerSize + 2));
            
            // Draw percentage label on segment (if segment is large enough)
            if (segmentAngle > 12) { // Only show label for segments > 12 degrees
                double labelAngle = currentAngle - segmentAngle / 2;
                double labelRadius = (chartRadius + innerRadius) / 2.0;
                int labelX = (int)(centerX + Math.cos(Math.toRadians(labelAngle)) * labelRadius);
                int labelY = (int)(centerY - Math.sin(Math.toRadians(labelAngle)) * labelRadius);
                
                // Calculate percentage
                double percentage = (data.cost / grandTotal) * 100;
                String labelText = String.format("%.1f%%", percentage);
                
                // High-contrast text color for maximum readability
                // Check if label should be white or dark based on segment color brightness
                Color labelColor;
                int segmentBrightness = (baseColor.getRed() + baseColor.getGreen() + baseColor.getBlue()) / 3;
                if (segmentBrightness > 160) {
                    // Light segment - use dark text
                    labelColor = isDark ? new Color(50, 50, 50) : new Color(33, 33, 33);
                } else {
                    // Dark segment - use white text
                    labelColor = Color.WHITE;
                }
                
                g2.setFont(g2.getFont().deriveFont(Font.BOLD, 11f));
                FontMetrics labelFm = g2.getFontMetrics();
                int labelWidth = labelFm.stringWidth(labelText);
                
                // Draw subtle shadow for contrast (minimal, professional)
                Color shadowColor = labelColor.equals(Color.WHITE) 
                    ? new Color(0, 0, 0, 150) 
                    : new Color(255, 255, 255, 180);
                g2.setColor(shadowColor);
                g2.drawString(labelText, labelX - labelWidth / 2 + 1, labelY + labelFm.getAscent() / 2 + 1);
                
                // Draw main label text
                g2.setColor(labelColor);
                g2.drawString(labelText, labelX - labelWidth / 2, labelY + labelFm.getAscent() / 2);
            }
            
            currentAngle -= segmentAngle;
        }
        
        // Draw total cost ABOVE the chart (bold and prominent)
        drawTotalCostAbove(g2, width);
        
        // Draw member/user name above chart (below total cost, above chart)
        drawMemberNameAboveChart(g2, width);
        
        // Draw legend
        drawLegend(g2, width);
        
        // Draw inline details card
        drawMemberDetailsCard(g2, width);
        
        g2.dispose();
    }
    
    /**
     * Draw total cost above the chart
     */
    private void drawTotalCostAbove(Graphics2D g2, int width) {
        if (memberCosts.isEmpty() || grandTotal == 0) return;
        
        int totalTextY = centerY - chartRadius - 55;
        String totalText = "Total Cost: " + costUtil.formatCost(grandTotal) + " / month";
        
        g2.setColor(AppTheme.getForegroundColor());
        g2.setFont(g2.getFont().deriveFont(Font.BOLD, 20f));
        FontMetrics fm = g2.getFontMetrics();
        int textWidth = fm.stringWidth(totalText);
        
        g2.drawString(totalText, (width - textWidth) / 2, totalTextY);
    }
    
    /**
     * Draw member/user name above the chart (prominently displayed)
     * Shows the currently selected member's name, or "All Members" if none selected
     */
    private void drawMemberNameAboveChart(Graphics2D g2, int width) {
        // Position: below total cost, above chart
        int nameY = centerY - chartRadius - 15;
        
        String displayText;
        if (selectedSegment >= 0 && selectedSegment < memberCosts.size()) {
            MemberCostData selectedData = memberCosts.get(selectedSegment);
            displayText = selectedData.memberName;
        } else {
            displayText = "All Members";
        }
        
        // Draw clean label text — no shadow to avoid double-render/strikethrough look
        g2.setColor(AppTheme.getSecondaryTextColor());
        g2.setFont(g2.getFont().deriveFont(Font.PLAIN, 14f));
        FontMetrics nameFm = g2.getFontMetrics();
        int textWidth = nameFm.stringWidth(displayText);
        g2.drawString(displayText, (width - textWidth) / 2, nameY);
    }
    
    private void drawLegend(Graphics2D g2, int width) {
        if (memberCosts.isEmpty()) return;
        
        boolean isDark = AppTheme.isDarkMode();
        
        // Horizontal legend below donut chart
        int legendStartY = centerY + chartRadius + 45; // Below donut
        int legendItemHeight = 35; // Slightly smaller for cleaner look
        int padding = 20;
        int totalItems = memberCosts.size();
        
        // Calculate item width based on available space - ensure even spacing
        int availableWidth = width - (padding * 2);
        // Distribute space evenly, ensuring minimum spacing between items
        int minSpacing = 12;
        int totalSpacingNeeded = (totalItems - 1) * minSpacing;
        int itemWidth = totalItems > 0 ? (availableWidth - totalSpacingNeeded) / totalItems : availableWidth;
        int spacing = totalItems > 1 ? minSpacing : 0;
        int currentX = padding;
        
        for (int i = 0; i < memberCosts.size(); i++) {
            MemberCostData data = memberCosts.get(i);
            boolean isHovered = (hoveredSegment == i);
            boolean isSelected = (selectedSegment == i);
            
            int x = currentX;
            int y = legendStartY;
            
            // Store clickable area for this legend item (includes circle + name)
            int clickAreaWidth = itemWidth;
            Rectangle clickArea = new Rectangle(x - 3, y - 3, clickAreaWidth + 6, legendItemHeight + 6);
            
            // Modern legend item with rounded background (on hover/select)
            if (isHovered || isSelected) {
                // Draw rounded background with shadow
                Color cardBg = isDark ? new Color(35, 39, 45) : new Color(250, 250, 250);
                g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.95f));
                
                // Shadow with theme-aware opacity
                int shadowAlpha = isDark ? 50 : 25;
                g2.setColor(new Color(0, 0, 0, shadowAlpha));
                g2.fillRoundRect((int)clickArea.getX(), (int)clickArea.getY(), 
                    (int)clickArea.getWidth(), (int)clickArea.getHeight(), 8, 8);
                
                // Background
                g2.setColor(cardBg);
                g2.fillRoundRect((int)clickArea.getX() + 1, (int)clickArea.getY() + 1, 
                    (int)clickArea.getWidth() - 2, (int)clickArea.getHeight() - 2, 8, 8);
                
                // Border with member color
                g2.setColor(new Color(data.color.getRed(), data.color.getGreen(), data.color.getBlue(), 
                    isDark ? 200 : 150));
                g2.setStroke(new BasicStroke(2.5f));
                g2.drawRoundRect((int)clickArea.getX() + 1, (int)clickArea.getY() + 1, 
                    (int)clickArea.getWidth() - 2, (int)clickArea.getHeight() - 2, 8, 8);
                
                g2.setComposite(AlphaComposite.SrcOver);
            }
            
            // Color circle (more modern than square) - positioned for name beside it
            int circleX = x;
            int circleY = y + (legendItemHeight - 18) / 2; // Vertically center the circle
            int circleSize = 18; // Slightly smaller for better alignment with text
            
            Color circleColor = data.color;
            if (isHovered || isSelected) {
                // Slightly brighter on hover for better visibility
                float brightness = isDark ? 0.2f : 0.15f;
                circleColor = new Color(
                    Math.min(255, (int)(circleColor.getRed() + brightness * (255 - circleColor.getRed()))),
                    Math.min(255, (int)(circleColor.getGreen() + brightness * (255 - circleColor.getGreen()))),
                    Math.min(255, (int)(circleColor.getBlue() + brightness * (255 - circleColor.getBlue())))
                );
            }
            g2.setColor(circleColor);
            g2.fillOval(circleX, circleY, circleSize, circleSize);
            
            // Border around color circle with theme-aware color
            Color circleBorder = isDark 
                ? new Color(255, 255, 255, isHovered || isSelected ? 180 : 100)
                : new Color(0, 0, 0, isHovered || isSelected ? 120 : 80);
            g2.setColor(circleBorder);
            g2.setStroke(new BasicStroke(isHovered || isSelected ? 2.5f : 1.5f));
            g2.drawOval(circleX, circleY, circleSize, circleSize);
            
            // Member name directly beside color circle (format: ● Member Name)
            g2.setColor(isHovered || isSelected ? 
                AppTheme.getForegroundColor() : 
                AppTheme.getSecondaryTextColor());
            
            g2.setFont(g2.getFont().deriveFont(
                (isHovered || isSelected ? Font.BOLD : Font.PLAIN), 13f));
            
            FontMetrics nameFm = g2.getFontMetrics();
            
            int nameStartX = circleX + circleSize + 8; // Space between circle and name (compact)
            int textY = y + (legendItemHeight / 2) + (nameFm.getAscent() / 2) - 2; // Vertically centered with circle
            
            // Display only member name (no cost in legend)
            String displayName = data.memberName;
            int maxWidth = itemWidth - (circleSize + 15); // Leave space for circle and padding
            
            // Truncate only if absolutely necessary for very long names
            if (nameFm.stringWidth(displayName) > maxWidth) {
                while (nameFm.stringWidth(displayName + "...") > maxWidth && displayName.length() > 1) {
                    displayName = displayName.substring(0, displayName.length() - 1);
                }
                displayName = displayName + "...";
            }
            
            g2.drawString(displayName, nameStartX, textY);
            
            currentX += itemWidth + spacing;
        }
    }
    
    private String toHex(Color color) {
        return String.format("#%02X%02X%02X", color.getRed(), color.getGreen(), color.getBlue());
    }
    
    private String escapeHtml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;")
                   .replace("<", "&lt;")
                   .replace(">", "&gt;")
                   .replace("\"", "&quot;");
    }
    
    // Data classes
    private static class MemberCostData {
        final String memberName;
        double cost;
        final Color color;
        final List<MedicationCost> medications;
        
        MemberCostData(String memberName, double cost, Color color, List<MedicationCost> medications) {
            this.memberName = memberName;
            this.cost = cost;
            this.color = color;
            this.medications = medications;
        }
    }
    
    private static class MedicationCost {
        final String name;
        final double monthlyCost;
        
        MedicationCost(String name, double monthlyCost) {
            this.name = name;
            this.monthlyCost = monthlyCost;
        }
    }
}

