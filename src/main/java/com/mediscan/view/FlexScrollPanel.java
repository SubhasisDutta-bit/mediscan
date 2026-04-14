package com.mediscan.view;

import java.awt.*;
import javax.swing.*;

public class FlexScrollPanel extends JPanel implements Scrollable {
	private final boolean trackWidth;
	private final boolean trackHeight;

	public FlexScrollPanel(LayoutManager lm, boolean trackWidth, boolean trackHeight) {
		super(lm);
		this.trackWidth = trackWidth;
		this.trackHeight = trackHeight;
	}

	@Override
	public Dimension getPreferredScrollableViewportSize() {
		return getPreferredSize();
	}

	@Override
	public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
		return 16;
	}

	@Override
	public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
		return Math.max(visibleRect.height - 16, 64);
	}

	@Override
	public boolean getScrollableTracksViewportWidth() {
		return trackWidth;
	}

	@Override
	public boolean getScrollableTracksViewportHeight() {
		return trackHeight;
	}
}