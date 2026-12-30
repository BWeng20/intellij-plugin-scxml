package com.bw.modelthings.intellij.settings;

import com.intellij.openapi.components.PersistentStateComponent;
import com.intellij.openapi.components.Service;
import com.intellij.openapi.components.SettingsCategory;
import com.intellij.openapi.components.State;
import com.intellij.openapi.components.Storage;
import com.intellij.openapi.project.Project;
import org.jetbrains.annotations.NotNull;

/**
 * Persistence service. Used by Configuration to store settings.
 */
@Service(Service.Level.PROJECT)
@State(
		name = "com.bw.modelthings.intellij.settings.State",
		storages = {@Storage("modelthingsScxmlSettings.xml")},
		category = SettingsCategory.PLUGINS
)
public final class PersistenceService implements PersistentStateComponent<Configuration>
{
	private Configuration _configuration = new Configuration();

	/**
	 * Gets the configuration of a project.
	 *
	 * @param project The project.
	 * @return The configuration, changes are stored.
	 */
	public static @NotNull Configuration getConfiguration(@NotNull Project project)
	{
		return project.getService(PersistenceService.class)
					  .getState();
	}

	@Override
	public @NotNull Configuration getState()
	{
		return _configuration;
	}

	@Override
	public void loadState(@NotNull Configuration configuration)
	{
		this._configuration = configuration;
	}
}
