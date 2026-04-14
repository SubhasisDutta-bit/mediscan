package com.mediscan.view;

import javax.swing.*;
import java.awt.*;
import com.mediscan.dao.MedicationStreakDAO;

public class StreakCard extends JPanel {
    private final StatCard internalCard;
    private final MedicationStreakDAO streakDao = new MedicationStreakDAO();
    private final String userId;

    public StreakCard(String userId) {
        this.userId = userId;
        setLayout(new BorderLayout());
        setOpaque(false);
        
        internalCard = new StatCard("Medication Streak", "0 Days", null, AppTheme.WARNING);
        add(internalCard, BorderLayout.CENTER);
    }

    public void reload() {
        int streak = streakDao.getCurrentStreak(userId);
        internalCard.setValue(streak + " Days");
    }
}
