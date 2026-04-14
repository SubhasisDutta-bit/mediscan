package com.mediscan.view;

import java.awt.*;
import javax.swing.*;

public class VerticalScrollPane extends JScrollPane {
	public VerticalScrollPane(JComponent content) {
		super(content, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
				ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		getVerticalScrollBar().setUnitIncrement(16);
		setBorder(null);
	}

	@Override
	public void setViewportView(Component view) {
		if (view instanceof JPanel panel) {
			// Wrap content in NORTH to preserve its natural height
			JPanel wrapper = new JPanel(new BorderLayout()) {
				@Override
				public Dimension getPreferredSize() {
					// Trick: always report full preferred height
					Dimension d = super.getPreferredSize();
					Container vp = getParent();
					if (vp instanceof JViewport v && d.height < v.getHeight()) {
						d.height = v.getHeight() + 1; // force scroll trigger
					}
					return d;
				}
			};
			wrapper.add(panel, BorderLayout.NORTH);
			super.setViewportView(wrapper);
		} else {
			super.setViewportView(view);
		}
	}
}