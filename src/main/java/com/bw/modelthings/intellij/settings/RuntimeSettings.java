package com.bw.modelthings.intellij.settings;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.components.PersistentStateComponent;
import com.intellij.openapi.components.RoamingType;
import com.intellij.openapi.components.Service;
import com.intellij.openapi.components.State;
import com.intellij.openapi.components.Storage;
import com.intellij.util.xmlb.XmlSerializerUtil;
import org.jetbrains.annotations.NotNull;

/**
 * The locations of the programs that execute FSMs.<br>
 * They are only valid for this computer, so they are neither part of the project nor synchronized with other computers.
 */
@Service(Service.Level.APP)
@State(
		name = "com.bw.modelthings.intellij.settings.Runtimes",
		storages = {@Storage(value = "modelthingsScxmlRuntimes.xml", roamingType = RoamingType.DISABLED)}
)
public final class RuntimeSettings implements PersistentStateComponent<RuntimeSettings>
{
	/**
	 * The program "rufsm" or the folder of a Cargo project that contains it. Empty to search for it.
	 */
	public String _rustRuntime = "";

	/**
	 * A folder with the libraries of the javaFSM trace server. Empty to use the one of this plugin.
	 */
	public String _javaRuntime = "";

	/**
	 * Home folder of the Java version to execute javaFSM. Empty to use the one of the IDE.
	 */
	public String _javaHome = "";

	/**
	 * Gets the settings.
	 */
	public static @NotNull RuntimeSettings getInstance()
	{
		return ApplicationManager.getApplication()
								 .getService(RuntimeSettings.class);
	}

	@Override
	public @NotNull RuntimeSettings getState()
	{
		return this;
	}

	@Override
	public void loadState(@NotNull RuntimeSettings settings)
	{
		XmlSerializerUtil.copyBean(settings, this);
	}
}
