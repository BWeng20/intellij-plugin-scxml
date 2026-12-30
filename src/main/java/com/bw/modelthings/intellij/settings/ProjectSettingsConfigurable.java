package com.bw.modelthings.intellij.settings;

import com.bw.modelthings.intellij.ScXmlSdkBundle;
import com.intellij.openapi.options.Configurable;
import com.intellij.openapi.project.Project;
import com.intellij.ui.components.JBCheckBox;
import com.intellij.ui.components.JBTextField;
import com.intellij.util.ui.FormBuilder;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.JComponent;
import javax.swing.JPanel;
import java.io.File;

/**
 * Configurable implementation for EP com.intellij.projectConfigurable
 */
public class ProjectSettingsConfigurable implements Configurable
{
	private final Project _theProject;

	private JPanel _editorComponent;
	private JBCheckBox _antialiasing;
	private JBCheckBox _fractionalMetrics;
	private JBCheckBox _strokeControlPure;
	private JBCheckBox _buffered;
	private JBCheckBox _zoomByMouseWheel;
	private JBTextField _includePaths;
	private JBTextField _rustRuntime;
	private JBTextField _javaRuntime;
	private JBTextField _javaHome;

	/**
	 * Creates a new instance. Called by the framework.
	 *
	 * @param project The project.
	 */
	public ProjectSettingsConfigurable(@NotNull Project project)
	{
		_theProject = project;
	}

	@Override
	public String getDisplayName()
	{
		return "SCXML SDK";
	}

	@Override
	public @Nullable JComponent createComponent()
	{
		if (_editorComponent == null)
		{
			_antialiasing = new JBCheckBox(ScXmlSdkBundle.message("settings.antialiasing"));
			_fractionalMetrics = new JBCheckBox(ScXmlSdkBundle.message("settings.fractionalMetrics"));
			_strokeControlPure = new JBCheckBox(ScXmlSdkBundle.message("settings.strokeControlPure"));
			_buffered = new JBCheckBox(ScXmlSdkBundle.message("settings.states.buffered"));
			_zoomByMouseWheel = new JBCheckBox(ScXmlSdkBundle.message("settings.zoomByCtrlKey"));
			_includePaths = new JBTextField();
			_rustRuntime = createField("settings.rustRuntime.default");
			_javaRuntime = createField("settings.javaRuntime.default");
			_javaHome = createField("settings.javaHome.default");

			_editorComponent = FormBuilder.createFormBuilder()
										  .addComponent(_antialiasing, 1)
										  .addComponent(_fractionalMetrics, 1)
										  .addComponent(_strokeControlPure, 1)
										  .addComponent(_buffered, 1)
										  .addComponent(_zoomByMouseWheel, 1)
										  .addLabeledComponent(ScXmlSdkBundle.message("settings.includePaths", File.pathSeparator), _includePaths, 1)
										  .addSeparator()
										  .addLabeledComponent(ScXmlSdkBundle.message("settings.rustRuntime"), _rustRuntime, 1)
										  .addLabeledComponent(ScXmlSdkBundle.message("settings.javaRuntime"), _javaRuntime, 1)
										  .addLabeledComponent(ScXmlSdkBundle.message("settings.javaHome"), _javaHome, 1)
										  .addComponentFillVertically(new JPanel(), 0)
										  .getPanel();
		}
		return _editorComponent;
	}

	private static @NotNull JBTextField createField(@NotNull String hintKey)
	{
		JBTextField field = new JBTextField();
		field.getEmptyText()
			 .setText(ScXmlSdkBundle.message(hintKey));
		return field;
	}

	@Override
	public boolean isModified()
	{
		Configuration configuration = PersistenceService.getConfiguration(_theProject);
		return configuration._buffered != _buffered.isSelected() ||
				configuration._antialiasing != _antialiasing.isSelected() ||
				configuration._fractionalMetrics != _fractionalMetrics.isSelected() ||
				configuration._strokeControlPure != _strokeControlPure.isSelected() ||
				configuration._zoomByMetaMouseWheelEnabled != _zoomByMouseWheel.isSelected() ||
				!configuration._includePaths.equals(_includePaths.getText()) ||
				!configuration._rustRuntime.equals(_rustRuntime.getText()) ||
				!configuration._javaRuntime.equals(_javaRuntime.getText()) ||
				!configuration._javaHome.equals(_javaHome.getText());
	}

	@Override
	public void apply()
	{
		Configuration configuration = PersistenceService.getConfiguration(_theProject);
		configuration._buffered = _buffered.isSelected();
		configuration._antialiasing = _antialiasing.isSelected();
		configuration._fractionalMetrics = _fractionalMetrics.isSelected();
		configuration._strokeControlPure = _strokeControlPure.isSelected();
		configuration._zoomByMetaMouseWheelEnabled = _zoomByMouseWheel.isSelected();
		configuration._includePaths = _includePaths.getText();
		configuration._rustRuntime = _rustRuntime.getText();
		configuration._javaRuntime = _javaRuntime.getText();
		configuration._javaHome = _javaHome.getText();

		_theProject.getMessageBus()
				   .syncPublisher(ConfigurationListener.TOPIC)
				   .configurationChanged(configuration);
	}

	@Override
	public void reset()
	{
		Configuration configuration = PersistenceService.getConfiguration(_theProject);
		_buffered.setSelected(configuration._buffered);
		_antialiasing.setSelected(configuration._antialiasing);
		_fractionalMetrics.setSelected(configuration._fractionalMetrics);
		_strokeControlPure.setSelected(configuration._strokeControlPure);
		_zoomByMouseWheel.setSelected(configuration._zoomByMetaMouseWheelEnabled);
		_includePaths.setText(configuration._includePaths);
		_rustRuntime.setText(configuration._rustRuntime);
		_javaRuntime.setText(configuration._javaRuntime);
		_javaHome.setText(configuration._javaHome);
	}
}
