package com.mediscan.util;

import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import javax.imageio.ImageIO;

public class ImageUtil {

	public static byte[] resizeToPng(byte[] input, int size) throws IOException {
		BufferedImage src = ImageIO.read(new ByteArrayInputStream(input));
		if (src == null)
			throw new IOException("Unsupported image");
		BufferedImage dst = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = dst.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.drawImage(src, 0, 0, size, size, null);
		g.dispose();
		ByteArrayOutputStream baos = new ByteArrayOutputStream();
		ImageIO.write(dst, "PNG", baos);
		return baos.toByteArray();
	}

	public static Image makeCircular(Image src, int size) {
		BufferedImage mask = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g2 = mask.createGraphics();
		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g2.setClip(new Ellipse2D.Float(0, 0, size, size));
		g2.drawImage(src, 0, 0, size, size, null);
		g2.dispose();
		return mask;
	}
}
