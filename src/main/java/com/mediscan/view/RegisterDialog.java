package com.mediscan.view;

import javax.swing.*;
import java.awt.*;
import com.formdev.flatlaf.FlatClientProperties;
import com.mediscan.controller.AuthController;

public class RegisterDialog extends JDialog {
	private static final long serialVersionUID = 8146168025904525270L;
	private final JTextField txtEmail = new JTextField(20);
	private final JTextField txtFirst = new JTextField(20);
	private final JTextField txtLast = new JTextField(20);
	private final JPasswordField txtPass = new JPasswordField(20);
	private final JButton btnCreate = new JButton("Create Account");
	private final AuthController controller = new AuthController();

	public RegisterDialog(Frame owner) {
		super(owner, "Create Account", true);
		setSize(420, 480);
		setLocationRelativeTo(owner);
		setResizable(false);
		
		JPanel p = new JPanel(new GridBagLayout());
		p.setBackground(AppTheme.getCardBackground());
		
		GridBagConstraints c = new GridBagConstraints();
		c.insets = new Insets(10, 20, 10, 20);
		c.gridwidth = GridBagConstraints.REMAINDER;
		c.fill = GridBagConstraints.HORIZONTAL;
		c.weightx = 1.0;
		c.gridy = 0;

		JLabel lblTitle = new JLabel("Sign Up");
		lblTitle.setFont(AppTheme.getTitleFont().deriveFont(28f));
		lblTitle.setForeground(AppTheme.PRIMARY);
		lblTitle.setHorizontalAlignment(SwingConstants.CENTER);
		p.add(lblTitle, c);
		
		c.gridy++;
		JLabel lblSub = new JLabel("Create a new patient or doctor account");
		lblSub.setFont(AppTheme.getSubHeaderFont());
		lblSub.setForeground(AppTheme.getSecondaryTextColor());
		lblSub.setHorizontalAlignment(SwingConstants.CENTER);
		c.insets = new Insets(0, 20, 20, 20);
		p.add(lblSub, c);

		// Inputs
		c.gridy++;
		c.insets = new Insets(5, 30, 5, 30);
		txtEmail.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Email Address");
		txtEmail.putClientProperty(FlatClientProperties.STYLE, "margin: 4,8,4,8");
		p.add(txtEmail, c);

		c.gridy++;
        c.insets = new Insets(5, 30, 5, 10);
        c.gridwidth = 1;
        txtFirst.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "First Name");
        txtFirst.putClientProperty(FlatClientProperties.STYLE, "margin: 4,8,4,8");
        JPanel nameRow = new JPanel(new GridLayout(1, 2, 10, 0));
        nameRow.setBorder(null);
        nameRow.setOpaque(false);
        nameRow.add(txtFirst);
        
        txtLast.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Last Name");
        txtLast.putClientProperty(FlatClientProperties.STYLE, "margin: 4,8,4,8");
        nameRow.add(txtLast);
        
        c.gridwidth = GridBagConstraints.REMAINDER;
        p.add(nameRow, c);

		c.gridy++;
		c.insets = new Insets(5, 30, 20, 30);
		txtPass.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Password");
		txtPass.putClientProperty(FlatClientProperties.STYLE, "showRevealButton: true; margin: 4,8,4,8");
		p.add(txtPass, c);

		c.gridy++;
		c.insets = new Insets(5, 30, 20, 30);
		btnCreate.setFont(AppTheme.getSubHeaderFont());
		btnCreate.setBackground(AppTheme.PRIMARY);
		btnCreate.setForeground(Color.WHITE);
		btnCreate.putClientProperty(FlatClientProperties.STYLE, "arc: 12; margin: 8,0,8,0");
		p.add(btnCreate, c);

		add(p);
		
		btnCreate.addActionListener(e -> handleRegistration());
		getRootPane().setDefaultButton(btnCreate);
	}

    private void handleRegistration() {
        if (!validateRequiredFields()) return;
        
        try {
            boolean ok = controller.register(txtEmail.getText().trim(), txtFirst.getText().trim(),
                    txtLast.getText().trim(), new String(txtPass.getPassword()));
            if (ok) {
                ToastNotification.show((JFrame) getOwner(), "Account created successfully", ToastNotification.Type.SUCCESS);
                dispose();
            } else {
                ToastNotification.show((JFrame) getOwner(), "User already exists", ToastNotification.Type.WARNING);
            }
        } catch (Exception ex) {
            ex.printStackTrace();
            ToastNotification.show((JFrame) getOwner(), "Error: " + ex.getMessage(), ToastNotification.Type.ERROR);
        }
    }

	private boolean validateRequiredFields() {
		String email = txtEmail.getText().trim();
		String fn = txtFirst.getText().trim();
		String ln = txtLast.getText().trim();
        String pwd = new String(txtPass.getPassword());
        
		if (email.isEmpty() || fn.isEmpty() || ln.isEmpty() || pwd.isEmpty()) {
            ToastNotification.show((JFrame) getOwner(), "All fields are required", ToastNotification.Type.WARNING);
			return false;
		}
		return true;
	}
}
