package com.bw.modelthings.intellij.run;

import com.bw.modelthings.intellij.ScXmlSdkBundle;
import com.bw.modelthings.intellij.settings.PathField;
import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory;
import com.intellij.openapi.options.ConfigurationException;
import com.intellij.openapi.options.SettingsEditor;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.io.FileUtil;
import com.intellij.ui.components.JBLabel;
import com.intellij.ui.components.JBTextField;
import com.intellij.util.ui.FormBuilder;
import com.intellij.util.ui.UIUtil;
import org.jetbrains.annotations.NotNull;

import javax.swing.JComponent;
import java.io.File;

/**
 * User interface to change a run configuration.
 */
class FsmSettingsEditor extends SettingsEditor<FsmRunConfiguration>
{
	private final PathField _file;
	private final PathField _workingDirectory;
	private final PathField _includePaths;
	private final JBTextField _runName = new JBTextField();
	private final JBTextField _tracePort = new JBTextField();
	private final JBTextField _token = new JBTextField();
	private final JBTextField _arguments = new JBTextField();

	FsmSettingsEditor(@NotNull Project project)
	{
		_file = new PathField(project, FileChooserDescriptorFactory.singleFile()
																  .withFileFilter(file -> "scxml".equalsIgnoreCase(file.getExtension())), false);
		_workingDirectory = new PathField(project, FileChooserDescriptorFactory.createSingleFolderDescriptor(), false);
		_includePaths = new PathField(project, FileChooserDescriptorFactory.createSingleFolderDescriptor(), true);
		_tracePort.getEmptyText()
				  .setText(ScXmlSdkBundle.message("run.port.default"));
	}

	@Override
	protected void resetEditorFrom(@NotNull FsmRunConfiguration configuration)
	{
		FsmRunOptions options = configuration.getOptions();
		_file.setText(FileUtil.toSystemDependentName(options.getFile()));
		_workingDirectory.setText(FileUtil.toSystemDependentName(options.getWorkingDirectory()));
		_runName.setText(options.getRunName());
		_includePaths.setText(options.getIncludePaths());
		_tracePort.setText(options.getTracePort() == 0 ? "" : String.valueOf(options.getTracePort()));
		_token.setText(options.getToken());
		_arguments.setText(options.getArguments());
	}

	@Override
	protected void applyEditorTo(@NotNull FsmRunConfiguration configuration) throws ConfigurationException
	{
		int port;
		try
		{
			port = _tracePort.getText()
							 .isBlank() ? 0 : Integer.parseInt(_tracePort.getText()
																		 .trim());
		}
		catch (NumberFormatException e)
		{
			port = -1;
		}
		if (port < 0 || port > 65535)
		{
			throw new ConfigurationException(ScXmlSdkBundle.message("run.error.port", _tracePort.getText()));
		}
		FsmRunOptions options = configuration.getOptions();
		// The same format as the paths of the IDE, otherwise the configuration is not found by the context menu.
		options.setFile(FileUtil.toSystemIndependentName(_file.getText()
															  .trim()));
		options.setWorkingDirectory(FileUtil.toSystemIndependentName(_workingDirectory.getText()
																					  .trim()));
		options.setRunName(_runName.getText()
								   .trim());
		options.setIncludePaths(_includePaths.getText());
		options.setTracePort(port);
		options.setToken(_token.getText()
							   .trim());
		options.setArguments(_arguments.getText());
	}

	/**
	 * Creates a text with several lines. Without a width, the dialog would be as wide as the text.
	 */
	private static @NotNull JBLabel createComment(@NotNull String html)
	{
		JBLabel label = new JBLabel("", UIUtil.ComponentStyle.SMALL, UIUtil.FontColor.BRIGHTER);
		int width = 80 * label.getFontMetrics(label.getFont())
							  .charWidth('x');
		label.setText("<html><body width=" + width + ">" + html + "</body></html>");
		return label;
	}

	@Override
	protected @NotNull JComponent createEditor()
	{
		return FormBuilder.createFormBuilder()
						  .addLabeledComponent(ScXmlSdkBundle.message("run.file"), _file)
						  .addTooltip(ScXmlSdkBundle.message("run.file.hint"))
						  .addLabeledComponent(ScXmlSdkBundle.message("run.name"), _runName)
						  .addTooltip(ScXmlSdkBundle.message("run.name.hint"))
						  .addLabeledComponent(ScXmlSdkBundle.message("run.workingDirectory"), _workingDirectory)
						  .addLabeledComponent(ScXmlSdkBundle.message("settings.includePaths", File.pathSeparator), _includePaths)
						  .addLabeledComponent(ScXmlSdkBundle.message("run.port"), _tracePort)
						  .addLabeledComponent(ScXmlSdkBundle.message("run.token"), _token)
						  .addLabeledComponent(ScXmlSdkBundle.message("run.arguments"), _arguments)
						  .addComponent(createComment(ScXmlSdkBundle.message("run.modes")))
						  .getPanel();
	}
}
