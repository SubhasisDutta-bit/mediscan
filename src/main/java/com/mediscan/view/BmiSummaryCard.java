package com.mediscan.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

import com.mediscan.dao.BmiRecordDAO;
import com.mediscan.dao.MemberDAO;
import com.mediscan.model.BmiRecord;
import com.mediscan.model.Member;
import com.mediscan.model.Principal;

public class BmiSummaryCard extends JPanel {
    private static final long serialVersionUID = 1L;
    
    private final Principal principal;
    private final MemberDAO memberDao = new MemberDAO();
    private final BmiRecordDAO bmiDao = new BmiRecordDAO();
    
    private JPanel summaryContainer;
    private JButton btnViewDetails;
    
    public BmiSummaryCard(Principal principal) {
        this.principal = principal;
        initComponents();
        refreshData();
    }
    
    private void initComponents() {
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createTitledBorder("BMI Overview"));
        
        // Summary container
        summaryContainer = new JPanel(new GridBagLayout());
        add(summaryContainer, BorderLayout.CENTER);
        
        // Footer with view details button
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        btnViewDetails = new JButton("View BMI Details");
        btnViewDetails.addActionListener(event -> {
            // This would navigate to BMI Tracking page
            // For now, just show a message
            javax.swing.JOptionPane.showMessageDialog(this, 
                "Navigate to 'BMI Tracking' page for detailed BMI management", 
                "BMI Details", 
                javax.swing.JOptionPane.INFORMATION_MESSAGE);
        });
        footer.add(btnViewDetails);
        add(footer, BorderLayout.SOUTH);
    }
    
    public void refreshData() {
        summaryContainer.removeAll();
        
        try {
            List<Member> members = memberDao.listActiveMemByUserId(principal.getUserId());
            GridBagConstraints c = new GridBagConstraints();
            c.insets = new Insets(4, 4, 4, 4);
            c.fill = GridBagConstraints.HORIZONTAL;
            c.weightx = 1.0;
            
            int row = 0;
            int totalMembers = 0;
            int membersWithBmi = 0;
            
            for (Member member : members) {
                totalMembers++;
                BmiRecord latestBmi = bmiDao.getLatestByMember(member.getId());
                
                if (latestBmi != null) {
                    membersWithBmi++;
                    JLabel memberLabel = createMemberLabel(member, latestBmi);
                    c.gridx = 0;
                    c.gridy = row++;
                    summaryContainer.add(memberLabel, c);
                }
            }
            
            if (membersWithBmi == 0) {
                JLabel noDataLabel = new JLabel("<html><center>No BMI data available<br><i>Click 'View BMI Details' to start tracking</i></center></html>");
                noDataLabel.setHorizontalAlignment(SwingConstants.CENTER);
                noDataLabel.setFont(noDataLabel.getFont().deriveFont(Font.ITALIC));
                noDataLabel.setForeground(Color.GRAY);
                c.gridx = 0;
                c.gridy = 0;
                summaryContainer.add(noDataLabel, c);
            } else if (membersWithBmi < totalMembers) {
                JLabel partialLabel = new JLabel("<html><center><i>" + (totalMembers - membersWithBmi) + " member(s) without BMI data</i></center></html>");
                partialLabel.setHorizontalAlignment(SwingConstants.CENTER);
                partialLabel.setFont(partialLabel.getFont().deriveFont(Font.ITALIC, 10f));
                partialLabel.setForeground(Color.GRAY);
                c.gridx = 0;
                c.gridy = row++;
                summaryContainer.add(partialLabel, c);
            }
            
        } catch (Exception e) {
            JLabel errorLabel = new JLabel("<html><center>Error loading BMI data<br><i>" + e.getMessage() + "</i></center></html>");
            errorLabel.setHorizontalAlignment(SwingConstants.CENTER);
            errorLabel.setForeground(Color.RED);
            GridBagConstraints c = new GridBagConstraints();
            c.gridx = 0;
            c.gridy = 0;
            summaryContainer.add(errorLabel, c);
        }
        
        summaryContainer.revalidate();
        summaryContainer.repaint();
    }
    
    private JLabel createMemberLabel(Member member, BmiRecord latestBmi) {
        String memberName = (member.getFullName() != null && !member.getFullName().isBlank()) 
            ? member.getFullName() : "Member #" + member.getId();
        
        String bmiText = String.format("%.1f (%s)", latestBmi.getBmi(), latestBmi.getBmiCategory());
        String color = getBmiColor(latestBmi.getBmiCategory());
        
        String html = String.format("<html><b>%s:</b> <span style='color:%s;'>BMI %s</span></html>", 
            memberName, color, bmiText);
        
        JLabel label = new JLabel(html);
        label.setFont(label.getFont().deriveFont(Font.PLAIN, 12f));
        return label;
    }
    
    private String getBmiColor(String category) {
        if ("Underweight".equals(category)) {
            return String.format("#%06x", AppTheme.INFO.getRGB() & 0xFFFFFF); // Blue
        } else if ("Normal".equals(category)) {
            return String.format("#%06x", AppTheme.SUCCESS.getRGB() & 0xFFFFFF); // Green
        } else if ("Overweight".equals(category)) {
            return String.format("#%06x", AppTheme.WARNING.getRGB() & 0xFFFFFF); // Orange
        } else if ("Obese".equals(category)) {
            return String.format("#%06x", AppTheme.DANGER.getRGB() & 0xFFFFFF); // Red
        } else {
            return "#757575"; // Gray
        }
    }
}
