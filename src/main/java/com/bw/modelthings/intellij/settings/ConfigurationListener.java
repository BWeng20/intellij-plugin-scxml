package com.bw.modelthings.intellij.settings;

import com.intellij.util.messages.Topic;
import org.jetbrains.annotations.NotNull;

/**
 * MessageBus listener for Configuration changes.
 */
public interface ConfigurationListener
{
	/**
	 * Project topic for the listener.
	 */
	@Topic.ProjectLevel
	Topic<ConfigurationListener> TOPIC = Topic.create("SCXML Configuration", ConfigurationListener.class);

	/**
	 * Called if configuration has changed.
	 *
	 * @param config The changed configuration.
	 */
	void configurationChanged(@NotNull Configuration config);
}
