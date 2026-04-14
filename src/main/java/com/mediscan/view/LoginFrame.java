package com.mediscan.view;

import javax.swing.*;
import java.awt.*;
import com.formdev.flatlaf.FlatClientProperties;
import com.mediscan.controller.AuthController;
import com.mediscan.model.Principal;

public class LoginFrame extends JFrame {
	private static final long serialVersionUID = -7308314190160187012L;
	private final JTextField txtUser = new JTextField(20);
	private final JPasswordField txtPass = new JPasswordField(20);
	private final JButton btnLogin = new JButton("Login");
	private final JButton btnRegister = new JButton("Create Account");
	private final AuthController controller = new AuthController();

	public LoginFrame() {
		super("MediScan");
		setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
		setSize(400, 480);
		setLocationRelativeTo(null);
		setResizable(false);
		
		JPanel mainPanel = new JPanel(new GridBagLayout());
		mainPanel.setBackground(AppTheme.getCardBackground());
		
		GridBagConstraints c = new GridBagConstraints();
		c.insets = new Insets(10, 20, 10, 20);
		c.gridwidth = GridBagConstraints.REMAINDER;
		c.fill = GridBagConstraints.HORIZONTAL;
		c.weightx = 1.0;
		c.gridy = 0;

		// Logo / Title
		JLabel lblTitle = new JLabel("MediScan");
		lblTitle.setFont(AppTheme.getTitleFont().deriveFont(32f));
		lblTitle.setForeground(AppTheme.PRIMARY);
		lblTitle.setHorizontalAlignment(SwingConstants.CENTER);
		mainPanel.add(lblTitle, c);
		
		c.gridy++;
		JLabel lblSub = new JLabel("Welcome back. Please sign in.");
		lblSub.setFont(AppTheme.getSubHeaderFont());
		lblSub.setForeground(AppTheme.getSecondaryTextColor());
		lblSub.setHorizontalAlignment(SwingConstants.CENTER);
		c.insets = new Insets(0, 20, 40, 20);
		mainPanel.add(lblSub, c);

		// Inputs
		c.gridy++;
		c.insets = new Insets(5, 30, 5, 30);
		txtUser.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Email Address");
		txtUser.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, true);
		txtUser.putClientProperty(FlatClientProperties.STYLE, "margin: 4,8,4,8");
		mainPanel.add(txtUser, c);

		c.gridy++;
		c.insets = new Insets(10, 30, 30, 30);
		txtPass.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Password");
		txtPass.putClientProperty(FlatClientProperties.STYLE, "showRevealButton: true; margin: 4,8,4,8");
		mainPanel.add(txtPass, c);

		// Actions
		c.gridy++;
		c.insets = new Insets(5, 30, 10, 30);
		btnLogin.setFont(AppTheme.getSubHeaderFont());
		btnLogin.setBackground(AppTheme.PRIMARY);
		btnLogin.setForeground(Color.WHITE);
		btnLogin.putClientProperty(FlatClientProperties.STYLE, "arc: 12; margin: 8,0,8,0");
		mainPanel.add(btnLogin, c);

		c.gridy++;
		c.insets = new Insets(0, 30, 20, 30);
		btnRegister.putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON);
		btnRegister.setForeground(AppTheme.PRIMARY);
		btnRegister.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		mainPanel.add(btnRegister, c);

		setContentPane(mainPanel);
		
		btnLogin.addActionListener(e -> doLogin());
		btnRegister.addActionListener(e -> doRegister());
		
		getRootPane().setDefaultButton(btnLogin);
	}

	private void doLogin() {
		String user = txtUser.getText().trim();
		String pass = new String(txtPass.getPassword());
		
        if (user.isEmpty() || pass.isEmpty()) {
            ToastNotification.show(this, "Please enter email and password", ToastNotification.Type.WARNING);
            return;
        }

		try {
			Principal principal = controller.login(user, pass);

			if (principal != null) {
				LoadingDialog loading = new LoadingDialog(this);
				loading.setVisible(true);
				// Build main window on EDT after login; avoids pointless worker + invokeAndWait indirection
				SwingUtilities.invokeLater(() -> {
					try {
						MainFrame main = new MainFrame(principal);
						loading.dispose();
						main.setVisible(true);
						dispose();
					} catch (Exception ex) {
						loading.dispose();
						ex.printStackTrace();
						ToastNotification.show(LoginFrame.this, "Failed to load dashboard", ToastNotification.Type.ERROR);
					}
				});

			} else {
                ToastNotification.show(this, "Invalid credentials", ToastNotification.Type.ERROR);
                txtPass.setText("");
                txtPass.requestFocus();
			}
		} catch (Exception ex) {
			ex.printStackTrace();
			ToastNotification.show(this, "Error: " + ex.getMessage(), ToastNotification.Type.ERROR);
		}
	}

	private void doRegister() {
		new RegisterDialog(this).setVisible(true);
	}
}
