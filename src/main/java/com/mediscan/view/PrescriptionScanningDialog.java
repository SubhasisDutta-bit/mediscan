package com.mediscan.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.JSplitPane;
import javax.swing.BoxLayout;
import javax.swing.JDialog;

import com.mediscan.dao.HealthIssueDAO;
import com.mediscan.dao.PrescriptionDAO;
import com.mediscan.dao.PrescriptionMedicineDAO;
import com.mediscan.model.Prescription;
import com.mediscan.model.PrescriptionMedicine;
import com.mediscan.util.EnhancedOCRUtil;
import com.mediscan.util.OCRUtil;
import com.mediscan.util.PDFProcessingUtil;

/**
 * COMPREHENSIVE PRESCRIPTION SCANNING DIALOG
 * 
 * WORKFLOW: 1. User uploads handwritten prescription image 2. OCR extracts text
 * from image 3. Auto-fills form fields with extracted data 4. User reviews and
 * edits if needed 5. Saves prescription to database 6. Generates formatted
 * report (Word/PDF)
 * 
 * FEATURES: - Image upload with preview - OCR text extraction - Auto-fill form
 * fields - Medicine list management - Report generation - Image preprocessing
 * for better OCR
 */
public class PrescriptionScanningDialog extends JDialog {

    private final Prescription prescription;
    // Health issue to medication plan map, main source of truth
    private final Map<String, List<PrescriptionMedicine>> healthIssueToMedications = new HashMap<>();
    private byte[] uploadedImageData;
    private String extractedText;

    // UI Components
    private JTextField doctorField, clinicField, diagnosisField;
    private JTextArea notesArea, ocrPreviewArea;
    private JLabel imagePreviewLabel;
    private JButton uploadButton, scanButton;
    // Dynamic containers to allow UI refresh when OCR mapping changes
    private JPanel medicinePanel; // holds grouped medicines per health issue
    private JPanel centerContent; // holds form + medicinePanel

    // OCR and processing
    private final OCRUtil ocrUtil;
    private final boolean ocrAvailable;

    // DAOs for database operations
    private PrescriptionDAO prescriptionDAO;
    private PrescriptionMedicineDAO medicineDAO;
    private HealthIssueDAO healthIssueDAO;

    private Long targetMemberId; // Member ID for whom this prescription is being created

    /**
     * Constructor for creating a new prescription
     * 
     * @param parent   Parent window
     * @param memberId ID of the member for whom this prescription is being created
     *                 (null uses SELF member)
     */
    public PrescriptionScanningDialog(Window parent, Long memberId) {
        this(parent, memberId, null);
    }

    /**
     * Constructor for loading an existing prescription
     * 
     * @param parent         Parent window
     * @param memberId       ID of the member (can be null, will be loaded from
     *                       prescription if editing existing)
     * @param prescriptionId ID of existing prescription to load (null for new
     *                       prescription)
     */
    public PrescriptionScanningDialog(Window parent, Long memberId, Long prescriptionId) {
        super(parent, "Prescription Scanner & Report Generator", java.awt.Dialog.ModalityType.APPLICATION_MODAL);

        this.targetMemberId = memberId;
        prescription = new Prescription();

        // Initialize OCR
        ocrUtil = OCRUtil.getInstance();
        ocrAvailable = ocrUtil.isOCRAvailable();

        // Initialize DAOs
        try {
            prescriptionDAO = new PrescriptionDAO();
            medicineDAO = new PrescriptionMedicineDAO();
            healthIssueDAO = new HealthIssueDAO();
        } catch (Exception e) {
            System.err.println("Error initializing DAOs: " + e.getMessage());
            e.printStackTrace();
        }

        initialize();

        // Load existing prescription data if ID is provided
        if (prescriptionId != null && prescriptionId > 0) {
            loadPrescriptionFromDB(prescriptionId);
        }

        pack();
        setLocationRelativeTo(parent);
    }

    private void initialize() {
        getContentPane().setLayout(new BorderLayout());
        getContentPane().setPreferredSize(new Dimension(1000, 700));

        // Create main panels
        JPanel leftPanel = createLeftPanel(); // Image upload & OCR
        JPanel centerPanel = createCenterPanel(); // Prescription Details (form + medicines)

        // Add panels to dialog (remove right-side staging/report panel)
        getContentPane().add(leftPanel, BorderLayout.WEST);
        getContentPane().add(centerPanel, BorderLayout.CENTER);

        // Bottom buttons
        getContentPane().add(createBottomPanel(), BorderLayout.SOUTH);
    }

    private JPanel createLeftPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createTitledBorder("📷 Image Upload & OCR"));
        // Enlarged extracted text area (more space for OCR preview)
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT);
        split.setResizeWeight(0.35);

        // Image upload section
        JPanel uploadPanel = new JPanel(new BorderLayout());

        imagePreviewLabel = new JLabel("No image uploaded", JLabel.CENTER);
        imagePreviewLabel.setPreferredSize(new Dimension(280, 200));
        imagePreviewLabel.setBorder(BorderFactory.createEtchedBorder());
        imagePreviewLabel.setBackground(Color.WHITE);
        imagePreviewLabel.setOpaque(true);

        uploadButton = new JButton("📁 Upload PDF/Image");
        uploadButton.addActionListener(_ -> uploadFile());

        scanButton = new JButton("🔍 Scan with OCR");
        scanButton.addActionListener(_ -> performOCR());
        scanButton.setEnabled(false);
        if (!ocrAvailable) {
            scanButton.setToolTipText("OCR is not available — Tesseract not found");
            scanButton.setForeground(Color.GRAY);
        }

        JButton pasteButton = new JButton("📋 Paste OCR Text");
        pasteButton.addActionListener(_ -> pasteOCRText());
        pasteButton.setToolTipText("Paste text from external OCR tool or manual input");

        // Status label for progress feedback
        JLabel statusLabel = new JLabel("Ready to upload", JLabel.CENTER);
        statusLabel.setForeground(new Color(70, 130, 180));
        statusLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));

        uploadPanel.add(imagePreviewLabel, BorderLayout.CENTER);
        uploadPanel.add(uploadButton, BorderLayout.NORTH);

        // Button panel with both Scan and Paste options
        JPanel buttonPanel = new JPanel(new GridLayout(1, 2, 5, 0));
        buttonPanel.add(scanButton);
        buttonPanel.add(pasteButton);
        uploadPanel.add(buttonPanel, BorderLayout.SOUTH);

        split.setTopComponent(uploadPanel);

        // Enlarged OCR preview area below
        JPanel ocrPanel = new JPanel(new BorderLayout());
        ocrPanel.setBorder(BorderFactory.createTitledBorder("📝 Extracted Text"));

        ocrPreviewArea = new JTextArea(20, 50);
        ocrPreviewArea.setEditable(true);
        ocrPreviewArea.setLineWrap(true);
        ocrPreviewArea.setWrapStyleWord(true);
        ocrPreviewArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 14));

        JScrollPane ocrScroll = new JScrollPane(ocrPreviewArea);
        ocrPanel.add(ocrScroll, BorderLayout.CENTER);

        // OCR status
        JLabel ocrStatusLabel = new JLabel();
        if (ocrAvailable) {
            ocrStatusLabel.setText("✅ OCR Available");
            ocrStatusLabel.setForeground(Color.GREEN);
        } else {
            ocrStatusLabel.setText("⚠️ OCR Not Available - Manual Input Only");
            ocrStatusLabel.setForeground(Color.ORANGE);
        }
        ocrPanel.add(ocrStatusLabel, BorderLayout.SOUTH);

        split.setBottomComponent(ocrPanel);

        panel.add(split, BorderLayout.CENTER);
        return panel;
    }

    private JPanel createCenterPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createTitledBorder("📋 Prescription Details"));

        JPanel formPanel = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(5, 5, 5, 5);
        g.anchor = GridBagConstraints.WEST;
        g.fill = GridBagConstraints.HORIZONTAL;

        int row = 0;

        // Doctor Name
        g.gridx = 0;
        g.gridy = row;
        g.weightx = 0;
        formPanel.add(new JLabel("Doctor Name:"), g);
        g.gridx = 1;
        g.gridy = row;
        g.weightx = 1;
        doctorField = new JTextField(20);
        // Add listener to save changes immediately to DB
        doctorField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                savePrescriptionField("doctor_name", doctorField.getText());
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                savePrescriptionField("doctor_name", doctorField.getText());
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                savePrescriptionField("doctor_name", doctorField.getText());
            }
        });
        formPanel.add(doctorField, g);
        row++;

        // Clinic/Hospital
        g.gridx = 0;
        g.gridy = row;
        g.weightx = 0;
        formPanel.add(new JLabel("Clinic/Hospital:"), g);
        g.gridx = 1;
        g.gridy = row;
        g.weightx = 1;
        clinicField = new JTextField(20);
        // Add listener to save changes immediately to DB
        clinicField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                savePrescriptionField("clinic_hospital", clinicField.getText());
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                savePrescriptionField("clinic_hospital", clinicField.getText());
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                savePrescriptionField("clinic_hospital", clinicField.getText());
            }
        });
        formPanel.add(clinicField, g);
        row++;

        // Prescription Date
        g.gridx = 0;
        g.gridy = row;
        g.weightx = 0;
        formPanel.add(new JLabel("Date:"), g);
        g.gridx = 1;
        g.gridy = row;
        g.weightx = 1;
        JSpinner dateSpinner = new JSpinner(new javax.swing.SpinnerDateModel());
        dateSpinner.setEditor(new javax.swing.JSpinner.DateEditor(dateSpinner, "yyyy-MM-dd"));
        dateSpinner.setValue(java.util.Calendar.getInstance().getTime());
        formPanel.add(dateSpinner, g);
        row++;

        // Diagnosis
        g.gridx = 0;
        g.gridy = row;
        g.weightx = 0;
        formPanel.add(new JLabel("Diagnosis:"), g);
        g.gridx = 1;
        g.gridy = row;
        g.weightx = 1;
        diagnosisField = new JTextField(20);
        // Add listener to save changes immediately to DB
        diagnosisField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                savePrescriptionField("diagnosis", diagnosisField.getText());
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                savePrescriptionField("diagnosis", diagnosisField.getText());
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                savePrescriptionField("diagnosis", diagnosisField.getText());
            }
        });
        formPanel.add(diagnosisField, g);
        row++;

        // Notes
        g.gridx = 0;
        g.gridy = row;
        g.weightx = 0;
        formPanel.add(new JLabel("Notes:"), g);
        g.gridx = 1;
        g.gridy = row;
        g.weighty = 1;
        notesArea = new JTextArea(4, 20);
        notesArea.setLineWrap(true);
        notesArea.setWrapStyleWord(true);
        // Add listener to save changes immediately to DB
        notesArea.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                savePrescriptionField("notes", notesArea.getText());
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                savePrescriptionField("notes", notesArea.getText());
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                savePrescriptionField("notes", notesArea.getText());
            }
        });
        formPanel.add(new JScrollPane(notesArea), g);

        // Medicines table under the form, with Health Issue column (editable)
        // Initialize dynamic medicine panel container (empty at start)
        medicinePanel = new JPanel();
        medicinePanel.setLayout(new BoxLayout(medicinePanel, BoxLayout.Y_AXIS));
        medicinePanel.setBorder(BorderFactory.createTitledBorder("💊 Medicines"));

        centerContent = new JPanel(new BorderLayout());
        centerContent.add(formPanel, BorderLayout.NORTH);
        centerContent.add(new JScrollPane(medicinePanel), BorderLayout.CENTER);
        panel.add(centerContent, BorderLayout.CENTER);

        return panel;
    }

    private JPanel createBottomPanel() {
        JPanel panel = new JPanel(new FlowLayout());

        JButton saveButton = new JButton("💾 Save Prescription");
        saveButton.addActionListener(_ -> savePrescription());

        JButton cancelButton = new JButton("❌ Cancel");
        cancelButton.addActionListener(_ -> dispose());

        panel.add(saveButton);
        panel.add(cancelButton);

        return panel;
    }

    private void uploadFile() {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(
                new FileNameExtensionFilter("Images and PDFs", "jpg", "jpeg", "png", "bmp", "gif", "pdf"));
        chooser.setDialogTitle("Select Prescription File (PDF or Image)");

        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File file = chooser.getSelectedFile();
            String fileName = file.getName().toLowerCase();

            updateStatus("📁 File uploaded successfully!", Color.GREEN);

            try {
                if (fileName.endsWith(".pdf")) {
                    // Handle PDF file
                    handlePDFUpload(file);
                } else {
                    // Handle image file
                    handleImageUpload(file);
                }

                // Automatically start OCR after upload
                updateStatus("🔍 Running OCR...", Color.BLUE);
                performOCR();

            } catch (Exception e) {
                updateStatus("❌ Error: " + e.getMessage(), Color.RED);
                JOptionPane.showMessageDialog(this, "Error processing file: " + e.getMessage(), "Upload Error",
                        JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void handleImageUpload(File imageFile) throws IOException {
        BufferedImage image = ImageIO.read(imageFile);
        if (image == null) {
            throw new IOException(
                    "Could not read image file. Please ensure the file is a valid image format (JPG, PNG, BMP, GIF).");
        }

        // Convert to RGB format to ensure compatibility
        BufferedImage rgbImage = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g2d = rgbImage.createGraphics();
        g2d.drawImage(image, 0, 0, null);
        g2d.dispose();

        // Convert to byte array with better error handling
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        boolean success = ImageIO.write(rgbImage, "png", baos);
        if (!success) {
            throw new IOException("Failed to convert image to PNG format.");
        }
        uploadedImageData = baos.toByteArray();

        // Display preview
        displayImagePreview(rgbImage);
        scanButton.setEnabled(true);
    }

    private void handlePDFUpload(File pdfFile) throws Exception {
        updateStatus("📄 Converting PDF to image...", Color.BLUE);

        try {
            // Use PDFBox to convert PDF to image
            BufferedImage image = convertPDFToImage(pdfFile);
            if (image == null) {
                throw new Exception("Failed to convert PDF to image. The PDF may be corrupted or password-protected.");
            }

            // Convert to RGB format for better compatibility
            BufferedImage rgbImage = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D g2d = rgbImage.createGraphics();
            g2d.drawImage(image, 0, 0, null);
            g2d.dispose();

            // Convert to byte array
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            boolean success = ImageIO.write(rgbImage, "png", baos);
            if (!success) {
                throw new Exception("Failed to convert PDF image to PNG format.");
            }
            uploadedImageData = baos.toByteArray();

            // Display preview
            displayImagePreview(rgbImage);
            scanButton.setEnabled(true);

            updateStatus("✅ PDF converted successfully! Ready for OCR.", Color.GREEN);

        } catch (Exception e) {
            updateStatus("❌ PDF conversion failed: " + e.getMessage(), Color.RED);
            throw new Exception("PDF conversion failed: " + e.getMessage(), e);
        }
    }

    /**
     * Convert PDF file to BufferedImage using PDFBox
     */
    private BufferedImage convertPDFToImage(File pdfFile) throws Exception {
        // Check if PDF is valid first
        if (!PDFProcessingUtil.isValidPDF(pdfFile)) {
            throw new Exception("Invalid PDF file. This could be due to:\n" + "• PDF is corrupted or damaged\n"
                    + "• PDF is password-protected\n" + "• PDF has no readable content\n"
                    + "• PDF format is not supported\n\n"
                    + "Try converting your handwritten document to JPG/PNG instead, or use a different PDF converter.");
        }

        // Get PDF info
        PDFProcessingUtil.PDFInfo pdfInfo = PDFProcessingUtil.getPDFInfo(pdfFile);
        if (pdfInfo.isEncrypted) {
            throw new Exception("PDF is password-protected. Please use an unencrypted PDF file.");
        }

        if (pdfInfo.numberOfPages == 0) {
            throw new Exception("PDF file has no pages to process.");
        }

        // Convert first page to image
        BufferedImage image = PDFProcessingUtil.convertPDFToImage(pdfFile);
        if (image == null) {
            throw new Exception(
                    "Failed to convert PDF to image. The PDF may be corrupted or contain unsupported content.");
        }

        // Check if this is a placeholder image (PDFBox not available)
        if (image.getWidth() == 800 && image.getHeight() == 1000) {
            // This might be a placeholder image, check if it contains our instruction text
            // For now, we'll proceed with the image but show a warning
            System.out.println("Warning: PDF processing may be using fallback mode due to missing PDFBox library.");
        }

        return image;
    }

    private void updateStatus(String message, Color color) {
        // Preserve extracted OCR text, append status on a new line
        String current = ocrPreviewArea.getText();
        // Strip any previous status line (after last blank line separator)
        int sep = current.lastIndexOf("\n\n[Status] ");
        String baseText = (sep >= 0) ? current.substring(0, sep).trim() : current.trim();

        StringBuilder sb = new StringBuilder();
        if (!baseText.isEmpty()) {
            sb.append(baseText).append("\n\n");
        }
        sb.append("[Status] ").append(message);
        ocrPreviewArea.setText(sb.toString());
        ocrPreviewArea.setForeground(color);
    }

    private void displayImagePreview(BufferedImage image) {
        // Scale image for preview
        int maxWidth = 280;
        int maxHeight = 200;

        int width = image.getWidth();
        int height = image.getHeight();

        double scaleX = (double) maxWidth / width;
        double scaleY = (double) maxHeight / height;
        double scale = Math.min(scaleX, scaleY);

        int newWidth = (int) (width * scale);
        int newHeight = (int) (height * scale);

        BufferedImage scaledImage = new BufferedImage(newWidth, newHeight, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2d = scaledImage.createGraphics();
        g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2d.drawImage(image, 0, 0, newWidth, newHeight, null);
        g2d.dispose();

        imagePreviewLabel.setIcon(new ImageIcon(scaledImage));
        imagePreviewLabel.setText("");
    }

    private void performOCR() {
        if (uploadedImageData == null) {
            JOptionPane.showMessageDialog(this, "Please upload an image first.");
            return;
        }

        // Show progress dialog with timeout handling and cancel button
        JDialog progressDialog = new JDialog(this, "Processing OCR...", true);
        progressDialog.setSize(400, 150);
        progressDialog.setLocationRelativeTo(this);
        progressDialog.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);

        JLabel progressLabel = new JLabel("Extracting text from image...", JLabel.CENTER);
        JLabel statusLabel = new JLabel("This may take a few moments for handwritten text", JLabel.CENTER);
        statusLabel.setFont(new Font(Font.SANS_SERIF, Font.ITALIC, 10));
        statusLabel.setForeground(Color.GRAY);

        // Perform OCR in background with timeout
        SwingWorker<String, Void> worker = new SwingWorker<String, Void>() {
            private volatile boolean cancelled = false;

            @Override
            protected String doInBackground() throws Exception {
                // Set a shorter timeout for OCR processing (15 seconds)
                long startTime = System.currentTimeMillis();
                long timeout = 15000; // 15 seconds
                if (ocrAvailable) {
                    try {
                        // Validate image data first
                        if (uploadedImageData == null || uploadedImageData.length == 0) {
                            throw new Exception("No image data available for OCR processing");
                        }

                        // Use full OCR with image preprocessing
                        BufferedImage image = ImageIO.read(new ByteArrayInputStream(uploadedImageData));
                        if (image == null) {
                            throw new Exception("Could not read image data for OCR processing");
                        }

                        // Check for cancellation and timeout before preprocessing
                        if (cancelled || isCancelled()) {
                            throw new Exception("OCR processing cancelled by user");
                        }
                        if (System.currentTimeMillis() - startTime > timeout) {
                            throw new Exception("OCR processing timeout - image may be too complex or large");
                        }

                        // Preprocess image for better OCR accuracy
                        BufferedImage processedImage = EnhancedOCRUtil.preprocessImage(image);
                        if (processedImage == null) {
                            throw new Exception("Image preprocessing failed");
                        }

                        // Check for cancellation and timeout before OCR
                        if (cancelled || isCancelled()) {
                            throw new Exception("OCR processing cancelled by user");
                        }
                        if (System.currentTimeMillis() - startTime > timeout) {
                            throw new Exception("OCR processing timeout - image may be too complex or large");
                        }

                        // Convert processed image back to byte array
                        ByteArrayOutputStream baos = new ByteArrayOutputStream();
                        boolean success = ImageIO.write(processedImage, "png", baos);
                        if (!success) {
                            throw new Exception("Failed to convert processed image to PNG format");
                        }
                        byte[] processedImageData = baos.toByteArray();

                        // Perform OCR with timeout check
                        String result = ocrUtil.extractText(processedImageData, "image/png");

                        // Final cancellation and timeout check
                        if (cancelled || isCancelled()) {
                            throw new Exception("OCR processing cancelled by user");
                        }
                        if (System.currentTimeMillis() - startTime > timeout) {
                            throw new Exception("OCR processing timeout - text extraction took too long");
                        }

                        return result;
                    } catch (IOException e) {
                        throw new Exception("Failed to process image for OCR: " + e.getMessage(), e);
                    } catch (Exception e) {
                        throw new Exception("OCR processing failed: " + e.getMessage(), e);
                    }
                } else {
                    // Fallback to manual input
                    return "";
                }
            }

            @Override
            protected void done() {
                progressDialog.dispose();

                try {
                    if (isCancelled()) {
                        updateStatus("❌ OCR cancelled by user", Color.ORANGE);
                        return;
                    }

                    extractedText = get();
                    ocrPreviewArea.setText(extractedText);

                    if (ocrAvailable && !extractedText.trim().isEmpty()) {
                        updateStatus("✅ Text extracted! Auto-filling form...", Color.GREEN);

                        // Automatically trigger auto-fill after OCR completes
                        SwingUtilities.invokeLater(() -> {
                            autoFillFromOCR();

                            // After auto-fill, show success message
                            updateStatus("✅ Form auto-filled successfully! Please review the data.", Color.GREEN);

                            JOptionPane.showMessageDialog(PrescriptionScanningDialog.this,
                                    "✅ OCR completed!\n📝 Form auto-filled!\n\nPlease review the extracted data before saving.",
                                    "Success", JOptionPane.INFORMATION_MESSAGE);
                        });
                    } else {
                        updateStatus("⚠️ OCR not available or no text extracted", Color.ORANGE);
                        JOptionPane.showMessageDialog(PrescriptionScanningDialog.this,
                                "OCR not available. Please enter prescription details manually.",
                                "Manual Input Required", JOptionPane.WARNING_MESSAGE);
                    }

                } catch (Exception e) {
                    String errorMessage = e.getMessage();
                    if (errorMessage.contains("timeout")) {
                        updateStatus("⏰ OCR timeout: " + errorMessage, Color.ORANGE);
                        JOptionPane.showMessageDialog(PrescriptionScanningDialog.this,
                                "OCR processing timed out. This may happen with:\n" + "• Very large or complex images\n"
                                        + "• Poor quality handwritten text\n" + "• Very small text\n\n"
                                        + "Please try with a clearer, higher quality image or enter details manually.",
                                "OCR Timeout", JOptionPane.WARNING_MESSAGE);
                    } else if (errorMessage.contains("image == null")) {
                        updateStatus("❌ Image processing failed: " + errorMessage, Color.RED);
                        JOptionPane.showMessageDialog(PrescriptionScanningDialog.this,
                                "Failed to process the uploaded image.\n\n" + "Please ensure:\n"
                                        + "• The file is a valid image format (JPG, PNG, BMP, GIF)\n"
                                        + "• The image is not corrupted\n" + "• The file size is reasonable\n\n"
                                        + "Try uploading a different image or enter details manually.",
                                "Image Processing Error", JOptionPane.ERROR_MESSAGE);
                    } else {
                        updateStatus("❌ OCR failed: " + errorMessage, Color.RED);
                        JOptionPane.showMessageDialog(PrescriptionScanningDialog.this,
                                "OCR processing failed: " + errorMessage + "\n\n"
                                        + "Please try with a different image or enter details manually.",
                                "OCR Error", JOptionPane.ERROR_MESSAGE);
                    }
                }
            }
        };

        // Create cancel button and UI setup
        JButton cancelButton = new JButton("Cancel");
        cancelButton.addActionListener(_ -> {
            worker.cancel(true);
            progressDialog.dispose();
            updateStatus("❌ OCR cancelled by user", Color.ORANGE);
        });

        // Cancel button already handles cancellation, no need for property change
        // listener

        JPanel progressPanel = new JPanel(new BorderLayout());
        progressPanel.add(progressLabel, BorderLayout.CENTER);
        progressPanel.add(statusLabel, BorderLayout.SOUTH);

        JPanel buttonPanel = new JPanel(new FlowLayout());
        buttonPanel.add(cancelButton);

        JPanel mainPanel = new JPanel(new BorderLayout());
        mainPanel.add(progressPanel, BorderLayout.CENTER);
        mainPanel.add(buttonPanel, BorderLayout.SOUTH);

        progressDialog.add(mainPanel);

        // Start the background work BEFORE showing the modal dialog to avoid EDT
        // blocking
        worker.execute();
        progressDialog.setVisible(true);
    }

    private void autoFillFromOCR() {
        String fullText = ocrPreviewArea.getText().trim();
        if (fullText.isEmpty())
            return;
        String text = fullText;
        if (fullText.contains("--- Status ---")) {
            text = fullText.substring(0, fullText.indexOf("--- Status ---")).trim();
        }
        if (text.isEmpty())
            return;
        EnhancedOCRUtil.OCRResult result = EnhancedOCRUtil.extractAllFields(text);

        // Fill doctor/clinic
        doctorField.setText(result.doctor != null ? result.doctor : "");
        clinicField.setText(result.clinic != null ? result.clinic : "");

        // Fill all parsed health issues in Diagnosis as CSV
        if (result.healthIssues != null && !result.healthIssues.isEmpty()) {
            diagnosisField.setText(String.join(", ", result.healthIssues));
        }

        // Build disease -> medicines map and flat medicines list for table
        healthIssueToMedications.clear();

        // Ensure all parsed health issues are present as keys (even before meds
        // assignment)
        if (result.healthIssues != null && !result.healthIssues.isEmpty()) {
            for (String issueName : result.healthIssues) {
                String normalized = issueName != null ? issueName.trim() : "";
                healthIssueToMedications.computeIfAbsent(normalized, _ -> new java.util.ArrayList<>());
            }
        }

        if (result.medicines != null) {
            int orderIdx = 0;
            for (EnhancedOCRUtil.OCRMedicine om : result.medicines) {
                PrescriptionMedicine pm = convertToPrescriptionMedicine(om);
                // Note: healthIssue is tracked in healthIssueToMedications map, not in
                // PrescriptionMedicine object

                // Assign ambiguous meds by order if no explicit health issue
                String keyCandidate = (om.healthIssue != null && !om.healthIssue.isBlank()) ? om.healthIssue
                        : (result.healthIssues != null && !result.healthIssues.isEmpty()
                                ? result.healthIssues.get(orderIdx % result.healthIssues.size())
                                : "");
                String key = keyCandidate != null ? keyCandidate.trim() : "";
                healthIssueToMedications.computeIfAbsent(key, _ -> new java.util.ArrayList<>()).add(pm);
                orderIdx++;
            }
        }

        // Refresh UI components
        // No need to refresh groupedTable or HealthIssueMedTableModel here,
        // as the display is now handled by createGroupedHealthIssuesPanel.
        onMasterMapChanged();
        updateStatus("✓ All fields auto-filled! Review & Save.", Color.GREEN);
    }

    private PrescriptionMedicine convertToPrescriptionMedicine(EnhancedOCRUtil.OCRMedicine om) {
        PrescriptionMedicine pm = new PrescriptionMedicine();
        String rawName = om.name != null ? om.name : "";

        // Strength: prefer OCR-parsed strength (parsed in
        // EnhancedOCRUtil.extractAllFields)
        String strength = om.strength;
        System.out.println("[OCR→Med] name=\"" + rawName + "\" OCR-strength=\"" + strength + "\"");
        if (strength == null || strength.isBlank()) {
            // Fallback: try to extract from dose text
            String searchText = rawName.replace('@', '0');
            if (om.dose != null && !om.dose.isBlank()) {
                searchText = searchText + " " + om.dose.replace('@', '0');
            }
            java.util.regex.Matcher sm = java.util.regex.Pattern
                    .compile("(\\d+\\.?\\d*\\s?(?:mg|mcg|g|ml|IU|units|%))", java.util.regex.Pattern.CASE_INSENSITIVE)
                    .matcher(searchText);
            if (sm.find()) {
                strength = sm.group(1).trim().replaceAll("\\s+", "");
            }
            System.out.println("[OCR→Med] Fallback strength=\"" + strength + "\" from: \"" + searchText + "\"");
        }
        pm.setStrength(strength);

        // Form: prefer OCR-parsed form (parsed in EnhancedOCRUtil.extractAllFields)
        String form = om.form;
        if (form == null || form.isBlank()) {
            // Fallback inference removed — form is now parsed upstream
            form = null;
        }
        pm.setForm(form);

        // Base medicine name: remove strength tokens and form words from the raw name
        String baseName = rawName.replaceAll("(?i)\\b(\\d+|[0-9@]+)\\s*(mg|mcg|g|ml|l|%|iu)\\b", "")
                .replaceAll("(?i)\\b(tablet|capsule|inhaler|syrup|injection|drops|cream|spray|powder|liquid)\\b", "")
                .replaceAll("\n", " ").replaceAll("\u00A0", " ").replaceAll("\u2013|\u2014", "-").replaceAll("\s+", " ")
                .trim();
        pm.setMedicineName(baseName);
        pm.setRoute(om.route);
        pm.setDose(om.dose);

        // Assign frequency/timing from OCR - priority: timing > frequency
        // Timing contains explicit times (e.g., "8:00 AM, 8:00 PM")
        // Frequency contains text like "2 times daily"
        String frequencyOrTiming = "As directed";
        if (om.timing != null && !om.timing.isBlank()) {
            frequencyOrTiming = om.timing.trim();
        } else if (om.frequency != null && !om.frequency.isBlank()) {
            frequencyOrTiming = om.frequency.trim();
        }
        pm.setFrequency(frequencyOrTiming);

        pm.setDurationText(om.durationText);
        pm.setDurationDays(om.durationDays);

        // Assign price_per_unit directly from OCR if available
        if (om.pricePerUnit != null) {
            pm.setPricePerUnit(om.pricePerUnit);
        } else if (om.price != null && !om.price.isBlank()) {
            // Try to parse price from text (e.g., "$120", "₹50")
            try {
                String priceStr = om.price.replaceAll("[^0-9.]", "");
                if (!priceStr.isEmpty()) {
                    pm.setPricePerUnit(Double.parseDouble(priceStr));
                }
            } catch (Exception e) {
                // Store price text in notes as fallback
                pm.setNotes(om.price);
            }
        }
        // PRN (as needed) tagging based on dose/frequency text
        if ((om.dose != null && om.dose.toLowerCase().contains("prn"))
                || (om.timing != null && om.timing.toLowerCase().contains("prn"))) {
            String cur = pm.getInstructions();
            pm.setInstructions((cur != null && !cur.isBlank() ? cur + " " : "") + "[PRN]");
        }
        // Intake times - advanced: If om.timing or om.instructions has distinct times,
        // you can parse & store as needed. (Model can be extended)
        // Start and End dates: Optionally calculate (setStartDate/EndDate) from
        // prescription date + durationDays
        // Mark as needing review if any required fields are blank
        // ... add further heuristics if your UI supports more advanced field display
        // below ...
        return pm;
    }

    private void savePrescription() {
        // Set prescription data
        prescription.setDoctorName(doctorField.getText().trim());
        prescription.setClinicHospital(clinicField.getText().trim());
        prescription.setDiagnosis(diagnosisField.getText().trim());
        prescription.setNotes(notesArea.getText().trim());
        prescription.setPrescriptionDate(LocalDate.now());

        if (uploadedImageData != null) {
            prescription.setPrescriptionImage(uploadedImageData);
            prescription.setImageMimeType("image/png");
        }

        // Determine member to save under
        Long memberIdToUse = targetMemberId;

        // If no member ID was provided, try to use SELF member as fallback
        if (memberIdToUse == null || memberIdToUse <= 0) {
            com.mediscan.model.Member self = com.mediscan.AppState.get().getCurrentUserSelfMember();
            if (self != null) {
                memberIdToUse = self.getId();
            } else {
                JOptionPane.showMessageDialog(this,
                        "No member selected. Please select a member before saving the prescription.", "No Member",
                        JOptionPane.WARNING_MESSAGE);
                System.err.println("[SAVE] Failed: No member ID available.");
                return;
            }
        }

        prescription.setMemberId(memberIdToUse);

        // Console dump of what will be saved
        System.out.println("[SAVE] Prescription -> memberId=" + memberIdToUse);
        System.out.println("[SAVE] Doctor: " + prescription.getDoctorName());
        System.out.println("[SAVE] Clinic: " + prescription.getClinicHospital());
        System.out.println("[SAVE] Diagnosis: " + prescription.getDiagnosis());
        System.out.println("[SAVE] Medicines to persist: " + healthIssueToMedications.size());

        // Persist to DB and sync with Health Issues + Medication Plan
        com.mediscan.dao.PrescriptionDAO pDao = new com.mediscan.dao.PrescriptionDAO();
        com.mediscan.dao.PrescriptionMedicineDAO pmDao = new com.mediscan.dao.PrescriptionMedicineDAO();
        com.mediscan.dao.HealthIssueDAO hiDao = new com.mediscan.dao.HealthIssueDAO();
        com.mediscan.dao.MedicationDAO medDao = new com.mediscan.dao.MedicationDAO();

        try {
            long prescriptionId = pDao.insert(prescription);
            System.out.println("[SAVE] New prescription id=" + prescriptionId);

            // Save medicines for prescription
            for (List<PrescriptionMedicine> medList : healthIssueToMedications.values()) {
                for (PrescriptionMedicine pm : medList) {
                    pm.setPrescriptionId(prescriptionId);
                    long pmId = pmDao.insert(com.mediscan.db.DBConnection.getInstance().getConnection(), pm); // transactional
                                                                                                              // insert
                                                                                                              // not
                                                                                                              // available;
                                                                                                              // fallback
                                                                                                              // simple
                                                                                                              // insert
                    System.out.println("[SAVE]   -> PrescriptionMedicine id=" + pmId + " name=" + pm.getMedicineName());
                }
            }

            // Health Issue + Medication Plan mapping from master diseaseToMeds
            List<com.mediscan.model.HealthIssue> existing = hiDao.listByMember(memberIdToUse);
            Set<String> curDiseases = new HashSet<>(healthIssueToMedications.keySet());
            for (com.mediscan.model.HealthIssue hi : existing) {
                if (!curDiseases.contains(hi.getName())) {
                    // TODO: delete unused issues if you want removal
                }
            }
            for (String disease : healthIssueToMedications.keySet()) {
                // upsert health issue for each disease
                Long healthIssueId = null;
                for (com.mediscan.model.HealthIssue hi : existing) {
                    if (hi.getName().equalsIgnoreCase(disease))
                        healthIssueId = hi.getId();
                }
                if (healthIssueId == null) {
                    com.mediscan.model.HealthIssue hi = new com.mediscan.model.HealthIssue();
                    hi.setMemberId(memberIdToUse);
                    hi.setName(disease);
                    hi.setDescription("Imported from prescription");
                    hi.setOccurredAt(java.time.Instant.now()); // <-- ensure NOT NULL for occurred_at
                    hi.setPrescriptionId(prescriptionId);
                    healthIssueId = hiDao.insert(hi);
                }
                // DB update of medications for this health issue
                List<com.mediscan.model.Medication> oldMeds = medDao.listByMember(memberIdToUse);
                for (com.mediscan.model.Medication old : oldMeds) {
                    if (old.getHealthIssueId() != null && old.getHealthIssueId().equals(healthIssueId)) {
                        boolean inMap = healthIssueToMedications.get(disease).stream()
                                .anyMatch(pm -> pm.getMedicineName().equalsIgnoreCase(old.getName())
                                        && Objects.equals(pm.getDose(), old.getDose()));
                        if (!inMap) {
                            // TODO: medDao.delete(old.getId()); // This line was commented out in the
                            // original file
                        }
                    }
                }
                for (PrescriptionMedicine pm : healthIssueToMedications.get(disease)) {
                    com.mediscan.model.Medication nm = new com.mediscan.model.Medication();
                    nm.setMemberId(memberIdToUse);
                    nm.setName(pm.getMedicineName());
                    nm.setStrength(pm.getStrength());
                    nm.setForm(pm.getForm());
                    nm.setRoute(pm.getRoute());
                    nm.setDose(pm.getDose());
                    nm.setInstructions(pm.getInstructions());
                    // Set PRN flag if instructions indicate as-needed usage
                    nm.setPrn(pm.getInstructions() != null && pm.getInstructions().toUpperCase().contains("PRN"));
                    // Assign price_per_unit from PrescriptionMedicine
                    nm.setPricePerUnit(pm.getPricePerUnit());
                    // Start date is required by DB; default to today
                    java.time.LocalDate start = java.time.LocalDate.now();
                    nm.setStartDate(start);
                    // Compute end date from duration if available
                    if (pm.getDurationDays() != null && pm.getDurationDays() > 0) {
                        nm.setEndDate(start.plusDays(pm.getDurationDays()));
                    }
                    nm.setHealthIssueId(healthIssueId);
                    nm.setPrescriptionId(prescriptionId);
                    // Fill all fields (timing, dose, price, duration) from pm
                    long medicationId = medDao.insert(nm);

                    // Create MedicationDoseTime entries from frequency if available
                    if (pm.getFrequency() != null && !pm.getFrequency().trim().isEmpty() && !nm.isPrn()) {
                        try {
                            java.util.List<java.time.LocalTime> times = com.mediscan.util.PrescriptionSyncUtil
                                    .parseFrequencyToTimes(pm.getFrequency());
                            if (!times.isEmpty()) {
                                com.mediscan.dao.MedicationDoseTimeDAO doseTimeDAO = new com.mediscan.dao.MedicationDoseTimeDAO();
                                for (java.time.LocalTime time : times) {
                                    doseTimeDAO.insert(medicationId, time);
                                }
                                System.out.println("[SAVE]   -> Created " + times.size()
                                        + " dose times for medication id=" + medicationId);
                            }
                        } catch (Exception e) {
                            System.err.println(
                                    "[SAVE] Warning: Failed to create MedicationDoseTime entries: " + e.getMessage());
                            // Continue - dose times are optional
                        }
                    }
                }
            }

            JOptionPane.showMessageDialog(this,
                    "Prescription saved successfully!\n" + "Doctor: " + prescription.getDoctorName() + "\n"
                            + "Medicines: " + healthIssueToMedications.size(),
                    "Save Complete", JOptionPane.INFORMATION_MESSAGE);

            dispose();
        } catch (Exception ex) {
            ex.printStackTrace();
            Throwable root = ex;
            while (root.getCause() != null)
                root = root.getCause();
            JOptionPane.showMessageDialog(this,
                    "Failed to save prescription: " + ex.getMessage()
                            + (root != ex ? "\nCause: " + root.getMessage() : ""),
                    "Save Error", JOptionPane.ERROR_MESSAGE);
        }
        onMasterMapChanged();
    }

    private void onMasterMapChanged() {
        updateHealthIssuesPanel(); // updates health issue UI/panel
        updateMedicationPlanPanel(); // updates med plan UI/panel
        updateDashboardSummary(); // updates dashboard/reminders/stats
    }

    // Backend-implemented panel hooks - leave as stubs if panel not present, fill
    // out if available
    private void updateHealthIssuesPanel() {
        // If you have a healthIssueTableModel, update it here:
        // healthIssueTableModel.setData(new ArrayList<>(diseaseToMeds.keySet()));
        // healthIssueTableModel.fireTableDataChanged();
    }

    private void updateMedicationPlanPanel() {
        if (medicinePanel == null)
            return;

        medicinePanel.removeAll();

        if (healthIssueToMedications.isEmpty()) {
            JPanel emptyPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
            emptyPanel.add(new JLabel("No medicines parsed yet."));
            medicinePanel.add(emptyPanel);
        } else {
            for (Map.Entry<String, List<PrescriptionMedicine>> entry : healthIssueToMedications.entrySet()) {
                String issue = entry.getKey() != null ? entry.getKey() : "General";
                List<PrescriptionMedicine> meds = entry.getValue();

                JPanel issuePanel = new JPanel(new BorderLayout());
                issuePanel.setBorder(BorderFactory.createTitledBorder(issue));

                JPanel medsPanel = new JPanel();
                medsPanel.setLayout(new BoxLayout(medsPanel, BoxLayout.Y_AXIS));

                if (meds != null && !meds.isEmpty()) {
                    for (PrescriptionMedicine med : meds) {
                        medsPanel.add(createMedicationPanel(med));
                    }
                } else {
                    JPanel noMeds = new JPanel(new FlowLayout(FlowLayout.LEFT));
                    noMeds.add(new JLabel("No medicines for this issue."));
                    medsPanel.add(noMeds);
                }

                issuePanel.add(medsPanel, BorderLayout.CENTER);
                medicinePanel.add(issuePanel);
            }
        }

        medicinePanel.revalidate();
        medicinePanel.repaint();
        if (centerContent != null) {
            centerContent.revalidate();
            centerContent.repaint();
        }
    }

    private void updateDashboardSummary() {
        // If you have a dashboard panel, update overall counts etc here
        // dashboardView.setCounts(diseaseToMeds.size(), ...);
    }

    // Call onMasterMapChanged() after every OCR extract, mapping change, user edit,
    // assignment etc.
    // For example, at the end of autoFillFromOCR, add:
    // onMasterMapChanged();

    // Remove legacy medicine table and field
    // Remove createGroupedHealthIssuesPanel method if not used in the code.
    // In all .addDocumentListener( ... ), use the correct anonymous inner class
    // instead of a lambda.
    // For example:
    /** Helper to create a simple DocumentListener that saves on every change. */
    private static javax.swing.event.DocumentListener fieldSaver(Runnable onChange) {
        return new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                onChange.run();
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                onChange.run();
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                onChange.run();
            }
        };
    }

    private JPanel createMedicationPanel(PrescriptionMedicine med) {
        // Use 2-column GridBagLayout (label | field) to prevent text overlap
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
        GridBagConstraints lc = new GridBagConstraints(); // label constraints
        lc.anchor = GridBagConstraints.EAST;
        lc.insets = new Insets(2, 4, 2, 4);
        GridBagConstraints fc = new GridBagConstraints(); // field constraints
        fc.fill = GridBagConstraints.HORIZONTAL;
        fc.weightx = 1.0;
        fc.insets = new Insets(2, 0, 2, 4);

        // Define field specs: label, initial value, column width, setter
        String[][] specs = { { "Name", med.getMedicineName() }, { "Strength", med.getStrength() },
                { "Form", med.getForm() }, { "Dose", med.getDose() }, { "Frequency", med.getFrequency() },
                { "Duration", med.getDurationText() }, { "Route", med.getRoute() },
                { "Price (₹)", med.getPricePerUnit() != null ? String.valueOf(med.getPricePerUnit()) : "" },
                { "Instructions", med.getInstructions() } };

        // Two fields per row (4 columns: label1, field1, label2, field2)
        int totalFields = specs.length;
        for (int i = 0; i < totalFields; i++) {
            int row = i / 2;
            int col = (i % 2) * 2;
            String label = specs[i][0];
            String value = specs[i][1] != null ? specs[i][1] : "";

            lc.gridx = col;
            lc.gridy = row;
            JLabel lbl = new JLabel(label + ":");
            lbl.setFont(lbl.getFont().deriveFont(Font.PLAIN, 11f));
            panel.add(lbl, lc);

            fc.gridx = col + 1;
            fc.gridy = row;
            JTextField tf = new JTextField(value, 12);
            // Highlight missing required fields
            boolean required = label.equals("Name") || label.equals("Strength") || label.equals("Dose")
                    || label.equals("Frequency");
            if (required && value.isBlank())
                tf.setBackground(new Color(255, 220, 220));

            final int idx = i;
            tf.getDocument().addDocumentListener(fieldSaver(() -> {
                String v = tf.getText();
                switch (specs[idx][0]) {
                case "Name" -> med.setMedicineName(v);
                case "Strength" -> med.setStrength(v);
                case "Form" -> med.setForm(v);
                case "Dose" -> med.setDose(v);
                case "Frequency" -> med.setFrequency(v);
                case "Duration" -> med.setDurationText(v);
                case "Route" -> med.setRoute(v);
                case "Price (₹)" -> {
                    try {
                        med.setPricePerUnit(v.isBlank() ? null : Double.parseDouble(v));
                    } catch (NumberFormatException ignore) {
                    }
                }
                case "Instructions" -> med.setInstructions(v);
                }
                saveMedicineToDB(med);
            }));
            panel.add(tf, fc);
        }
        return panel;
    }

    // For backward-compatibility/reporting/demo, expose prescription, all mapped
    // medicines, and extractedText
    public Prescription getPrescription() {
        return prescription;
    }

    public String getExtractedText() {
        return extractedText;
    }

    public java.util.List<PrescriptionMedicine> getMedicines() {
        java.util.List<PrescriptionMedicine> meds = new java.util.ArrayList<>();
        for (java.util.List<PrescriptionMedicine> sub : healthIssueToMedications.values()) {
            meds.addAll(sub);
        }
        return meds;
    }

    /**
     * Load prescription data from database and populate UI fields
     */
    private void loadPrescriptionFromDB(long prescriptionId) {
        if (prescriptionDAO == null) {
            System.err.println("PrescriptionDAO not initialized, cannot load prescription");
            return;
        }

        try {
            // Load prescription
            Prescription loadedPrescription = prescriptionDAO.findById(prescriptionId);
            if (loadedPrescription == null) {
                JOptionPane.showMessageDialog(this, "Prescription with ID " + prescriptionId + " not found.",
                        "Not Found", JOptionPane.WARNING_MESSAGE);
                return;
            }

            // Copy prescription data
            prescription.setId(loadedPrescription.getId());
            prescription.setMemberId(loadedPrescription.getMemberId());

            // Update targetMemberId to match loaded prescription to ensure consistency
            if (loadedPrescription.getMemberId() != null) {
                targetMemberId = loadedPrescription.getMemberId();
            }
            prescription.setDoctorName(loadedPrescription.getDoctorName());
            prescription.setClinicHospital(loadedPrescription.getClinicHospital());
            prescription.setDiagnosis(loadedPrescription.getDiagnosis());
            prescription.setNotes(loadedPrescription.getNotes());
            prescription.setPrescriptionDate(loadedPrescription.getPrescriptionDate());

            // Populate UI fields (temporarily disable listeners to avoid saving during
            // load)
            if (doctorField != null)
                doctorField
                        .setText(loadedPrescription.getDoctorName() != null ? loadedPrescription.getDoctorName() : "");
            if (clinicField != null)
                clinicField.setText(
                        loadedPrescription.getClinicHospital() != null ? loadedPrescription.getClinicHospital() : "");
            if (diagnosisField != null)
                diagnosisField
                        .setText(loadedPrescription.getDiagnosis() != null ? loadedPrescription.getDiagnosis() : "");
            if (notesArea != null)
                notesArea.setText(loadedPrescription.getNotes() != null ? loadedPrescription.getNotes() : "");

            // Load prescription medicines
            if (medicineDAO != null) {
                List<PrescriptionMedicine> medicines = medicineDAO.listByPrescription(prescriptionId);
                healthIssueToMedications.clear();

                // Group medicines by health issue (from diagnosis or use "General")
                // Since PrescriptionMedicine doesn't have healthIssue field, group by diagnosis
                // or use "General"
                String defaultHealthIssue = loadedPrescription.getDiagnosis() != null
                        && !loadedPrescription.getDiagnosis().trim().isEmpty() ? loadedPrescription.getDiagnosis()
                                : "General";
                for (PrescriptionMedicine pm : medicines) {
                    healthIssueToMedications.computeIfAbsent(defaultHealthIssue, k -> new java.util.ArrayList<>())
                            .add(pm);
                }

                // Refresh UI to show loaded medicines
                updateMedicationPlanPanel();
            }

            // Load prescription image if available
            if (loadedPrescription.getPrescriptionImage() != null
                    && loadedPrescription.getPrescriptionImage().length > 0) {
                uploadedImageData = loadedPrescription.getPrescriptionImage();
                try {
                    BufferedImage image = ImageIO.read(new ByteArrayInputStream(uploadedImageData));
                    if (image != null) {
                        displayImagePreview(image);
                        scanButton.setEnabled(true);
                    }
                } catch (IOException e) {
                    System.err.println("Error loading prescription image: " + e.getMessage());
                }
            }

            System.out.println("[LOAD] Successfully loaded prescription id=" + prescriptionId);

        } catch (Exception e) {
            System.err.println("Error loading prescription from database: " + e.getMessage());
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error loading prescription: " + e.getMessage(), "Load Error",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * Save a prescription field change immediately to database
     */
    private void savePrescriptionField(String fieldName, String value) {
        if (prescriptionDAO == null || prescription.getId() == null || prescription.getId() <= 0) {
            // Prescription not yet saved, will be saved on final save
            return;
        }

        try {
            // Update prescription object
            switch (fieldName) {
            case "doctor_name":
                prescription.setDoctorName(value);
                break;
            case "clinic_hospital":
                prescription.setClinicHospital(value);
                break;
            case "diagnosis":
                prescription.setDiagnosis(value);
                break;
            case "notes":
                prescription.setNotes(value);
                break;
            }

            // Save to database
            prescriptionDAO.update(prescription);

        } catch (Exception e) {
            System.err.println("Error saving prescription field " + fieldName + ": " + e.getMessage());
            e.printStackTrace();
            // Don't show error dialog for every keystroke, just log it
        }
    }

    /**
     * Save a medicine change immediately to database using insertOrUpdate
     */
    private void saveMedicineToDB(PrescriptionMedicine med) {
        if (medicineDAO == null) {
            return;
        }

        // Ensure prescription_id is set
        if (med.getPrescriptionId() == null || med.getPrescriptionId() <= 0) {
            if (prescription.getId() != null && prescription.getId() > 0) {
                med.setPrescriptionId(prescription.getId());
            } else {
                // Prescription not yet saved, will be saved with medicine on final save
                return;
            }
        }

        try {
            // Use insertOrUpdate to save medicine
            medicineDAO.insertOrUpdate(med);
        } catch (Exception e) {
            System.err.println("Error saving medicine to database: " + e.getMessage());
            e.printStackTrace();
            // Don't show error dialog for every keystroke, just log it
        }
    }
}
