
package com.mediscan.view;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.net.URL;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ScrollPaneConstants;
import javax.swing.Scrollable;

import com.mediscan.dao.UserProfileDAO;
import com.mediscan.model.Principal;

public class MainFrame extends JFrame {
	private static final long serialVersionUID = -4503705879885828428L;

	private final Principal principal;

	private final JTextField searchField = new JTextField(24);
	private final CardLayout cardLayout = new CardLayout();
	private final JPanel content = new JPanel(cardLayout);
    private NavPanel navPanel;
	private final JLabel nameRole = new JLabel();
	private final JLabel avatarLabel = new JLabel();
	private final JLabel srmLogoLabel = new JLabel();

	// Lazy-loaded panels — only constructed on first navigation
	private MemberPanel memberPanel;
	private HealthIssuePanel healthIssuePanel;
	private MedicationPanel medicationPanel;
	private TodaySchedulePanel todaySchedulePanel;
	private DashboardPanel dashboardPanel;
	private BmiPanel bmiPanel;
	private HealthPanel healthPanel;
	private PrescriptionsPanel prescriptionsPanel;

	// Track which panels have been added to the card layout
	private final java.util.Set<String> loadedPanels = new java.util.HashSet<>();

	public MainFrame(Principal principal) {		
		super("MediScan – Smart Prescription Assistant");
		this.principal = principal;
		setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
		setLayout(new BorderLayout());

		add(buildHeader(), BorderLayout.NORTH);

		navPanel = new NavPanel(this::handleNavSelection);
        navPanel.setPreferredSize(new Dimension(240, 0));
		add(navPanel, BorderLayout.WEST);

		// Only build the Dashboard upfront (it's the default view)
		dashboardPanel = new DashboardPanel(principal);
		dashboardPanel.setNavHandler(() -> navPanel.selectRoute("Today's Schedule"));
		dashboardPanel.setQuickActionHandler(route -> navPanel.selectRoute(route));

		add(buildContent(), BorderLayout.CENTER);

		// Initial selection
		handleNavSelection("Dashboard");

		Rectangle usable = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
		int w = (int) (usable.width * 0.92);
		int h = (int) (usable.height * 0.92);
		setMinimumSize(new Dimension(960, 600));
		pack();

		int finalW = Math.min(Math.max(getWidth(), w), usable.width);
		int finalH = Math.min(Math.max(getHeight(), h), usable.height);
		setSize(finalW, finalH);
		setLocationRelativeTo(null);

		// Optional: if the laptop is small (e.g., <1366 wide), maximize for comfort
		if (usable.width < 1366) {
			setExtendedState(JFrame.MAXIMIZED_BOTH);
		}
	}

	private static JComponent scroll(JComponent c) {
		JScrollPane sp = new JScrollPane(c, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
				ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		sp.getVerticalScrollBar().setUnitIncrement(16); // smoother scroll
		return sp;
	}

	private static final class VScrollPanel extends JPanel implements Scrollable {
		VScrollPanel(LayoutManager lm) {
			super(lm);
		}

		@Override
		public Dimension getPreferredScrollableViewportSize() {
			return getPreferredSize();
		}

		@Override
		public int getScrollableUnitIncrement(Rectangle r, int o, int d) {
			return 16;
		}

		@Override
		public int getScrollableBlockIncrement(Rectangle r, int o, int d) {
			return Math.max(r.height - 16, 64);
		}

		@Override
		public boolean getScrollableTracksViewportWidth() {
			return true;
		}

		@Override
		public boolean getScrollableTracksViewportHeight() {
			return false;
		}
	}

	private JComponent buildHeader() {
		JPanel header = new JPanel(new BorderLayout());
		header.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));

		// --- Left: Logo + Title ---
		JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
		left.setOpaque(false);

		loadSrmLogo(40);
		left.add(srmLogoLabel);

		JLabel title = new JLabel("MediScan – Smart Prescription Assistant");
		title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
		left.add(title);
		header.add(left, BorderLayout.WEST);

		// --- Center: Search box ---
		JPanel center = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
		searchField.setPreferredSize(new Dimension(320, 28));
		center.add(searchField);
		header.add(center, BorderLayout.CENTER);

		// --- Right: User name + avatar ---
		JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
		avatarLabel.setPreferredSize(new Dimension(40, 40));
		avatarLabel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		avatarLabel.setToolTipText("Click to edit profile");
		loadAvatar(40);
		avatarLabel.addMouseListener(new java.awt.event.MouseAdapter() {
			@Override
			public void mouseClicked(java.awt.event.MouseEvent e) {
				ProfileDialog dlg = new ProfileDialog(MainFrame.this, principal.getUserId(), updatedName -> {
					loadAvatar(40);
					nameRole.setText(updatedName + " (" + principal.getRole() + ")");
				}, principal);
				dlg.setVisible(true);
			}
		});
		nameRole.setText(principal.getDisplayName() + " (" + principal.getRole() + ")");
		right.add(nameRole);
		right.add(avatarLabel);
		header.add(right, BorderLayout.EAST);

		return header;
	}

	private void loadSrmLogo(int sizePx) {

		try {
			URL url = MainFrame.class.getResource("/srmlogo.png");
			if (url != null) {
				BufferedImage raw = ImageIO.read(url); // may return null if format unsupported
				if (raw != null) {
					Image scaled = raw.getScaledInstance(sizePx, sizePx, Image.SCALE_SMOOTH);
					srmLogoLabel.setIcon(new ImageIcon(scaled));
					srmLogoLabel.setPreferredSize(new Dimension(sizePx, sizePx));
				}
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	private void loadAvatar(int sizePx) {
		try {
			byte[] bytes = new UserProfileDAO().getAvatar(principal.getUserId());
			Image img;
			if (bytes != null && bytes.length > 0) {
				img = new ImageIcon(bytes).getImage();
			} else {
				try (InputStream in = getClass().getClassLoader().getResourceAsStream("user.png")) {
					if (in != null) {
						byte[] buf = in.readAllBytes();
						img = new ImageIcon(buf).getImage();
					} else {
						img = new BufferedImage(sizePx, sizePx, BufferedImage.TYPE_INT_ARGB);
					}
				} catch (Exception ex) {
					img = new BufferedImage(sizePx, sizePx, BufferedImage.TYPE_INT_ARGB);
				}
			}
			Image scaled = img.getScaledInstance(sizePx, sizePx, Image.SCALE_SMOOTH);
			avatarLabel.setIcon(new ImageIcon(scaled));
		} catch (Exception ex) {
			ex.printStackTrace();
		}
	}

	/**
	 * Lazily ensures the panel for a given route is constructed and added to content.
	 */
	private void ensurePanelLoaded(String sel) {
		if (loadedPanels.contains(sel)) return;

		JComponent panel = switch (sel) {
			case "Dashboard" -> scrollWrap(dashboardPanel, false, false);
			case "Prescriptions" -> {
				prescriptionsPanel = new PrescriptionsPanel();
				yield prescriptionsPanel;
			}
			case "Health Issues" -> {
				healthIssuePanel = new HealthIssuePanel(principal);
				yield healthIssuePanel;
			}
			case "Medication Plan" -> {
				medicationPanel = new MedicationPanel(principal);
				yield medicationPanel;
			}
			case "Today's Schedule" -> {
				todaySchedulePanel = new TodaySchedulePanel(principal);
				yield todaySchedulePanel;
			}
			case "Health Profile" -> {
				healthPanel = new HealthPanel();
				yield healthPanel;
			}
			case "BMI Tracking" -> {
				bmiPanel = new BmiPanel(principal);
				yield bmiPanel;
			}
			case "Settings" -> new SettingsPanel();
			case "Members" -> {
				memberPanel = new MemberPanel(principal);
				yield memberPanel;
			}
			case "Drug Safety" -> new DrugSafetyPanel();
			default -> null;
		};

		if (panel != null) {
			content.add(panel, sel);
			loadedPanels.add(sel);
		}
	}

	private void handleNavSelection(String sel) {
		if (sel == null) return;

		// Lazily construct the panel if not yet loaded
		ensurePanelLoaded(sel);

		cardLayout.show(content, sel);

		switch (sel) {
			case "Dashboard" -> dashboardPanel.reload();
			case "Health Profile" -> { if (healthPanel != null) healthPanel.reload(); }
			case "Prescriptions" -> { if (prescriptionsPanel != null) prescriptionsPanel.reload(); }
			case "Members" -> { if (memberPanel != null) memberPanel.reload(); }
			case "Health Issues" -> { if (healthIssuePanel != null) healthIssuePanel.reload(); }
			case "Medication Plan" -> { if (medicationPanel != null) medicationPanel.reload(); }
			case "Today's Schedule" -> { if (todaySchedulePanel != null) todaySchedulePanel.reload(); }
			case "BMI Tracking" -> { if (bmiPanel != null) bmiPanel.reload(); }
		}
	}

	private JComponent scrollWrap(JComponent content, boolean trackWidth, boolean trackHeight) {
		JPanel north = new JPanel(new BorderLayout());
		north.add(content, BorderLayout.NORTH);

		FlexScrollPanel scrollable = new FlexScrollPanel(new BorderLayout(), trackWidth, trackHeight);
		scrollable.add(north, BorderLayout.CENTER);

		JScrollPane sp = new JScrollPane(scrollable, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
				ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
		sp.getVerticalScrollBar().setUnitIncrement(16);
		return sp;
	}

	private JComponent buildContent() {
		// Only add Dashboard upfront — everything else is lazy
		content.add(scrollWrap(dashboardPanel, false, false), "Dashboard");
		loadedPanels.add("Dashboard");
		return content;
	}
}
