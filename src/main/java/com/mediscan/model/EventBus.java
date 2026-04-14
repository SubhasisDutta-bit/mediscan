package com.mediscan.model;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;

public final class EventBus {
	private static final PropertyChangeSupport PCS = new PropertyChangeSupport(EventBus.class);

	private EventBus() {
	}

	public static void addListener(AppEvent evt, PropertyChangeListener l) {
		PCS.addPropertyChangeListener(evt.name(), l);
	}

	public static void removeListener(AppEvent evt, PropertyChangeListener l) {
		PCS.removePropertyChangeListener(evt.name(), l);
	}

	public static void post(AppEvent evt, Object payload) {
		PCS.firePropertyChange(evt.name(), null, payload);
	}
}