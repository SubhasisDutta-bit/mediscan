package com.mediscan.view;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.UIManager;

import com.mediscan.dao.BmiRecordDAO;
import com.mediscan.dao.MemberDAO;
import com.mediscan.model.BmiRecord;
import com.mediscan.model.Member;

/**
 * BMI trend chart card. Does NOT have its own member selector —
 * the parent panel (BmiPanel) controls the member via setMemberId().
 */
public class BmiTrendCard extends JPanel {

    // ---- DAOs ----
    private final MemberDAO memberDao = new MemberDAO();
    private final BmiRecordDAO bmiDao = new BmiRecordDAO();

    // ---- Inputs ----
    private String userId;
    private Long currentMemberId;

    // ---- UI ----
    private final ChartCanvas chart = new ChartCanvas();
    
    public ChartCanvas getChart() {
        return chart;
    }

    public BmiTrendCard(String userId) {
        this.userId = userId;
        buildUI();
    }

    public void setUserId(String userId) {
        this.userId = userId;
        refreshData();
    }

    /**
     * Set the member ID to display BMI data for.
     * Called by the parent BmiPanel when member selection changes.
     */
    public void setMemberId(Long memberId) {
        this.currentMemberId = memberId;
        refreshData();
    }

    /** Public hook so Dashboard can refresh after data changes elsewhere. */
    public void reload() {
        refreshData();
    }

    // ---------------- UI ----------------

    private void buildUI() {
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createTitledBorder("BMI Trends"));

        // No member selector — controlled externally by BmiPanel
        chart.setPreferredSize(new Dimension(800, 300));
        add(chart, BorderLayout.CENTER);
    }

    // ---------------- Data & Chart ----------------

    private void refreshData() {
        List<LocalDate> xs = new ArrayList<>();
        List<Double> yBmi = new ArrayList<>();
        List<String> memberNames = new ArrayList<>();

        Long memberId = currentMemberId;
        
        // If no explicit member set, try first member for the user
        if (memberId == null && userId != null) {
            try {
                List<Member> members = memberDao.listActiveMemByUserId(userId);
                if (!members.isEmpty() && members.get(0).getId() != null) {
                    memberId = members.get(0).getId();
                }
            } catch (Exception ex) {
                // Ignore
            }
        }

        if (memberId != null) {
            try {
                List<BmiRecord> records = bmiDao.listByMember(memberId);
                Member member = null;
                try {
                    member = memberDao.findById(memberId);
                } catch (SQLException ex) {
                    // Handle database error silently
                }
                String memberName = (member != null && member.getFullName() != null) 
                    ? member.getFullName() : "Member #" + memberId;
                
                for (BmiRecord record : records) {
                    LocalDate date = record.getRecordedAt().atZone(ZoneId.systemDefault()).toLocalDate();
                    xs.add(date);
                    yBmi.add(record.getBmi());
                    memberNames.add(memberName);
                }
            } catch (SQLException ex) {
                // Handle database error silently
            } catch (Exception ex) {
                // Handle other errors silently
            }
        }

        // Sort by date ascending
        ArrayList<java.util.Map.Entry<LocalDate, Double>> sortedData = new ArrayList<>();
        for (int i = 0; i < xs.size(); i++) {
            sortedData.add(new java.util.AbstractMap.SimpleEntry<>(xs.get(i), yBmi.get(i)));
        }
        sortedData.sort(java.util.Map.Entry.comparingByKey());
        
        xs.clear();
        yBmi.clear();
        for (java.util.Map.Entry<LocalDate, Double> entry : sortedData) {
            xs.add(entry.getKey());
            yBmi.add(entry.getValue());
        }
        
        chart.setBmiData(xs, yBmi, memberNames);
    }

    /* ---------- THEME-AWARE BMI LINE CHART ---------- */

    public static class ChartCanvas extends JPanel {
        private List<LocalDate> dates = List.of();
        private List<Double> bmiValues = List.of();
        private List<String> memberNames = List.of();

        void setBmiData(List<LocalDate> dates, List<Double> bmiValues, List<String> memberNames) {
            this.dates = (dates != null) ? dates : List.of();
            this.bmiValues = (bmiValues != null) ? bmiValues : List.of();
            this.memberNames = (memberNames != null) ? memberNames : List.of();
            repaint();
        }

        // ---- theme helpers ----
        private boolean isDark() {
            try {
                return com.formdev.flatlaf.FlatLaf.isLafDark();
            } catch (Throwable t) {
                Color bg = UIManager.getColor("Panel.background");
                if (bg == null)
                    return false;
                int y = (int) (0.2126 * bg.getRed() + 0.7152 * bg.getGreen() + 0.0722 * bg.getBlue());
                return y < 128;
            }
        }

        private Color axisColor() {
            return AppTheme.getTextColor();
        }

        private Color bgColor() {
            return AppTheme.getCardBackground();
        }

        private Color frameColor() {
            return AppTheme.getBorderColor();
        }

        private Color gridColor() {
            return isDark() ? AppTheme.getBorderColor() : new Color(240, 240, 240);
        }

        private Color bmiLineColor() {
            return AppTheme.PRIMARY;
        }

        @Override
        protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth(), h = getHeight();
            int padL = 50, padR = 14, padT = 10;
            int labelHeight = 16;
            int padB = labelHeight;
            int px = padL, py = padT, pw = Math.max(1, w - padL - padR), ph = Math.max(1, h - padT - padB);

            g.setColor(bgColor());
            g.fillRect(px, py, pw, ph);
            g.setColor(frameColor());
            g.drawRect(px, py, pw, ph);

            if (dates.isEmpty() || bmiValues.isEmpty()) {
                g.setColor(axisColor());
                String msg = "No BMI data available";
                int sw = g.getFontMetrics().stringWidth(msg);
                g.drawString(msg, px + (pw - sw) / 2, py + ph / 2);
                g.dispose();
                return;
            }

            drawBmiChart(g, px, py, pw, ph);
            g.dispose();
        }

        private void drawBmiChart(Graphics2D g, int px, int py, int pw, int ph) {
            g.setFont(g.getFont().deriveFont(11f));

            double minBmi = bmiValues.stream().mapToDouble(Double::doubleValue).min().orElse(15.0);
            double maxBmi = bmiValues.stream().mapToDouble(Double::doubleValue).max().orElse(35.0);
            
            double range = maxBmi - minBmi;
            minBmi = Math.max(10, minBmi - range * 0.1);
            maxBmi = Math.min(50, maxBmi + range * 0.1);

            drawBmiZones(g, px, py, pw, ph, minBmi, maxBmi);

            int step = niceStep((int) (maxBmi - minBmi));
            g.setFont(g.getFont().deriveFont(10f));
            FontMetrics yFm = g.getFontMetrics();
            for (double bmi = Math.ceil(minBmi / step) * step; bmi <= maxBmi; bmi += step) {
                int gy = py + (int) Math.round((maxBmi - bmi) / (maxBmi - minBmi) * ph);
                g.setColor(gridColor());
                g.drawLine(px, gy, px + pw, gy);
                g.setColor(axisColor());
                String lbl = String.format("%.1f", bmi);
                int sw = yFm.stringWidth(lbl);
                g.drawString(lbl, px - 8 - sw, gy + yFm.getAscent() / 2);
            }

            drawXTicks(g, px, py, pw, ph);

            int n = dates.size();
            Path2D path = new Path2D.Double();
            boolean started = false;
            g.setStroke(new BasicStroke(2f));
            g.setColor(bmiLineColor());

            for (int i = 0; i < n; i++) {
                Double bmi = (i < bmiValues.size() ? bmiValues.get(i) : null);
                if (bmi == null) continue;
                
                int xx = px + (n == 1 ? pw / 2 : (int) Math.round(i / (double) (n - 1) * pw));
                int yy = py + (int) Math.round((maxBmi - bmi) / (maxBmi - minBmi) * ph);
                
                if (!started) {
                    path.moveTo(xx, yy);
                    started = true;
                } else {
                    path.lineTo(xx, yy);
                }
            }
            g.draw(path);

            for (int i = 0; i < n; i++) {
                Double bmi = (i < bmiValues.size() ? bmiValues.get(i) : null);
                if (bmi == null) continue;
                
                int xx = px + (n == 1 ? pw / 2 : (int) Math.round(i / (double) (n - 1) * pw));
                int yy = py + (int) Math.round((maxBmi - bmi) / (maxBmi - minBmi) * ph);
                
                g.setColor(Color.WHITE);
                g.fillOval(xx - 5, yy - 5, 10, 10);
                g.setColor(bmiLineColor());
                g.setStroke(new BasicStroke(2f));
                g.drawOval(xx - 5, yy - 5, 10, 10);
            }
        }

        private void drawBmiZones(Graphics2D g, int px, int py, int pw, int ph, double minBmi, double maxBmi) {
            if (18.5 >= minBmi && 18.5 <= maxBmi) {
                int y = py + (int) Math.round((maxBmi - 18.5) / (maxBmi - minBmi) * ph);
                g.setColor(new Color(AppTheme.INFO.getRed(), AppTheme.INFO.getGreen(), AppTheme.INFO.getBlue(), 50));
                g.fillRect(px, y, pw, py + ph - y);
            }

            if (25 >= minBmi && 18.5 <= maxBmi) {
                int y1 = py + (int) Math.round((maxBmi - 25) / (maxBmi - minBmi) * ph);
                int y2 = py + (int) Math.round((maxBmi - 18.5) / (maxBmi - minBmi) * ph);
                g.setColor(new Color(AppTheme.SUCCESS.getRed(), AppTheme.SUCCESS.getGreen(), AppTheme.SUCCESS.getBlue(), 50));
                g.fillRect(px, y1, pw, y2 - y1);
            }

            if (30 >= minBmi && 25 <= maxBmi) {
                int y1 = py + (int) Math.round((maxBmi - 30) / (maxBmi - minBmi) * ph);
                int y2 = py + (int) Math.round((maxBmi - 25) / (maxBmi - minBmi) * ph);
                g.setColor(new Color(AppTheme.WARNING.getRed(), AppTheme.WARNING.getGreen(), AppTheme.WARNING.getBlue(), 50));
                g.fillRect(px, y1, pw, y2 - y1);
            }

            if (30 >= minBmi) {
                int y = py + (int) Math.round((maxBmi - 30) / (maxBmi - minBmi) * ph);
                g.setColor(new Color(AppTheme.DANGER.getRed(), AppTheme.DANGER.getGreen(), AppTheme.DANGER.getBlue(), 50));
                g.fillRect(px, py, pw, y - py);
            }
        }

        private void drawXTicks(Graphics2D g, int px, int py, int pw, int ph) {
            int n = dates.size();
            if (n == 0) return;
            
            int xAxisY = py + ph;
            
            g.setColor(axisColor());
            g.drawLine(px, xAxisY, px + pw, xAxisY);
            
            g.setFont(g.getFont().deriveFont(10f));
            FontMetrics xFm = g.getFontMetrics();
            int labelBaseline = xAxisY + xFm.getAscent();
            
            int[] idx;
            if (n <= 5) {
                idx = new int[n];
                for (int i = 0; i < n; i++) idx[i] = i;
            } else {
                idx = new int[] { 0, n / 2, n - 1 };
            }
            
            for (int i : idx) {
                if (i < 0 || i >= n) continue;
                int xx = px + (n == 1 ? pw / 2 : (int) Math.round(i / (double) (n - 1) * pw));
                
                String lbl = dates.get(i).toString().substring(5); // "MM-dd"
                
                int sw = xFm.stringWidth(lbl);
                g.setColor(axisColor());
                g.drawString(lbl, xx - sw / 2, labelBaseline);
                
                g.drawLine(xx, xAxisY, xx, xAxisY + 4);
            }
        }

        private static int niceStep(int range) {
            if (range <= 5) return 1;
            if (range <= 10) return 2;
            if (range <= 25) return 5;
            if (range <= 50) return 10;
            return 20;
        }
    }
}
