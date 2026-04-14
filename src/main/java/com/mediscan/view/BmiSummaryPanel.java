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
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;

import com.mediscan.dao.BmiRecordDAO;
import com.mediscan.dao.MemberDAO;
import com.mediscan.model.BmiRecord;
import com.mediscan.model.Member;

public class BmiSummaryPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    
    private final String userId;
    private final MemberDAO memberDao = new MemberDAO();
    private final BmiRecordDAO bmiDao = new BmiRecordDAO();
    
    private JPanel summaryContainer;
    private JButton btnRefresh;
    
    public BmiSummaryPanel(String userId) {
        this.userId = userId;
        initComponents();
        refreshData();
    }
    
    private void initComponents() {
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createTitledBorder("BMI Summary - All Members"));
        
        // Header with refresh button
        JPanel header = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        btnRefresh = new JButton("Refresh");
        btnRefresh.addActionListener(e -> refreshData());
        header.add(btnRefresh);
        add(header, BorderLayout.NORTH);
        
        // Summary container
        summaryContainer = new JPanel(new GridBagLayout());
        JScrollPane scrollPane = new JScrollPane(summaryContainer);
        scrollPane.setBorder(null);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        add(scrollPane, BorderLayout.CENTER);
    }
    
    public void refreshData() {
        summaryContainer.removeAll();
        
        try {
            List<Member> members = memberDao.listActiveMemByUserId(userId);
            GridBagConstraints c = new GridBagConstraints();
            c.insets = new Insets(8, 8, 8, 8);
            c.fill = GridBagConstraints.HORIZONTAL;
            c.weightx = 1.0;
            
            int row = 0;
            for (Member member : members) {
                BmiRecord latestBmi = bmiDao.getLatestByMember(member.getId());
                
                JPanel memberCard = createMemberCard(member, latestBmi);
                c.gridx = 0;
                c.gridy = row++;
                summaryContainer.add(memberCard, c);
            }
            
            if (members.isEmpty()) {
                JLabel noDataLabel = new JLabel("No members found. Add members to track BMI.");
                noDataLabel.setHorizontalAlignment(SwingConstants.CENTER);
                noDataLabel.setFont(noDataLabel.getFont().deriveFont(Font.ITALIC));
                c.gridx = 0;
                c.gridy = 0;
                summaryContainer.add(noDataLabel, c);
            }
            
        } catch (Exception e) {
            JLabel errorLabel = new JLabel("Error loading BMI data: " + e.getMessage());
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
    
    private JPanel createMemberCard(Member member, BmiRecord latestBmi) {
        JPanel card = new JPanel(new BorderLayout());
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 1, 1, 1, new Color(230, 230, 230)),
                BorderFactory.createEmptyBorder(12, 12, 12, 12)));
        card.putClientProperty("JComponent.roundRect", true);
        card.putClientProperty("FlatLaf.style", "arc:16;");
        
        // Member name
        String memberName = (member.getFullName() != null && !member.getFullName().isBlank()) 
            ? member.getFullName() : "Member #" + member.getId();
        JLabel nameLabel = new JLabel(memberName);
        nameLabel.setFont(nameLabel.getFont().deriveFont(Font.BOLD, 14f));
        
        // BMI info
        JLabel bmiLabel;
        if (latestBmi != null) {
            String bmiText = String.format("BMI: %.1f (%s)", 
                latestBmi.getBmi(), latestBmi.getBmiCategory());
            bmiLabel = new JLabel("<html>" + bmiText + "<br>" + 
                "Weight: " + latestBmi.getWeight() + " kg<br>" +
                "Height: " + latestBmi.getHeight() + " cm<br>" +
                "Last updated: " + latestBmi.getRecordedAt().toString().substring(0, 10) + "</html>");
            
            // Color code based on BMI category
            String color = getBmiColor(latestBmi.getBmiCategory());
            bmiLabel.setText("<html><span style='color:" + color + ";'>" + bmiText + "</span><br>" + 
                "Weight: " + latestBmi.getWeight() + " kg<br>" +
                "Height: " + latestBmi.getHeight() + " cm<br>" +
                "Last updated: " + latestBmi.getRecordedAt().toString().substring(0, 10) + "</html>");
        } else {
            bmiLabel = new JLabel("<html>No BMI data available<br><i>Click 'Add BMI Record' to start tracking</i></html>");
            bmiLabel.setForeground(Color.GRAY);
        }
        
        card.add(nameLabel, BorderLayout.NORTH);
        card.add(bmiLabel, BorderLayout.CENTER);
        
        return card;
    }
    
    private String getBmiColor(String category) {
        if ("Underweight".equals(category)) {
            return "#2196F3"; // Blue
        } else if ("Normal".equals(category)) {
            return "#4CAF50"; // Green
        } else if ("Overweight".equals(category)) {
            return "#FF9800"; // Orange
        } else if ("Obese".equals(category)) {
            return "#F44336"; // Red
        } else {
            return "#757575"; // Gray
        }
    }
}

