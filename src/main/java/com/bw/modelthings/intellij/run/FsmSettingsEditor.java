package com.bw.modelthings.intellij.run;

import com.bw.modelthings.intellij.ScXmlSdkBundle;
import com.intellij.openapi.fileChooser.FileChooser;
import com.intellij.openapi.fileChooser.FileChooserDescriptor;
import com.intellij.openapi.options.ConfigurationException;
import com.intellij.openapi.options.SettingsEditor;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.TextFieldWithBrowseButton;
import com.intellij.openapi.util.io.FileUtil;
import com.intellij.openapi.vfs.LocalFileSystem;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.ui.components.JBTextField;
import com.intellij.util.ui.FormBuilder;
import org.jetbrains.annotations.NotNull;

import javax.swing.JComponent;
import java.io.File;

/**
 * User interface to change a run configuration.
 */
class FsmSettingsEditor extends SettingsEditor<FsmRunConfiguration>
{
	private final TextFieldWithBrowseButton _file = new TextFieldWithBrowseButton();
	private final TextFieldWithBrowseButton _workingDirectory = new TextFieldWithBrowseButton();
	private final JBTextField _includePaths = new JBTextField();
	private final JBTextField _tracePort = new JBTextField();
	private final JBTextField _token = new JBTextField();
	private final JBTextField _arguments = new JBTextField();

	FsmSettingsEditor(@NotNull Project project)
	{
		addChooser(_file, project, new FileChooserDescriptor(true, false, false, false, false, false)
				.withFileFilter(file -> "scxml".equalsIgnoreCase(file.getExtension())));
		addChooser(_workingDirectory, project, new FileChooserDescriptor(false, true, false, false, false, false));
		_tracePort.getEmptyText()
				  .setText(ScXmlSdkBundle.message("run.port.default"));
	}

	private static void addChooser(@NotNull TextFieldWithBrowseButton field, @NotNull Project project,
								   @NotNull FileChooserDescriptor descriptor)
	{
		field.addActionListener(e ->
		{
			VirtualFile current = field.getText()
									   .isBlank() ? null : LocalFileSystem.getInstance()
																		  .findFileByPath(FileUtil.toSystemIndependentName(field.getText()));
			FileChooser.chooseFile(descriptor, project, field, current, file -> field.setText(file.getPresentableUrl()));
		});
	}

	@Override
	protected void resetEditorFrom(@NotNull FsmRunConfiguration configuration)
	{
		FsmRunOptions options = configuration.getOptions();
		_file.setText(FileUtil.toSystemDependentName(options.getFile()));
		_workingDirectory.setText(FileUtil.toSystemDependentName(options.getWorkingDirectory()));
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
		options.setIncludePaths(_includePaths.getText());
		options.setTracePort(port);
		options.setToken(_token.getText()
							   .trim());
		options.setArguments(_arguments.getText());
	}

	@Override
	protected @NotNull JComponent createEditor()
	{
		return FormBuilder.createFormBuilder()
						  .addLabeledComponent(ScXmlSdkBundle.message("run.file"), _file)
						  .addTooltip(ScXmlSdkBundle.message("run.file.hint"))
						  .addLabeledComponent(ScXmlSdkBundle.message("run.workingDirectory"), _workingDirectory)
						  .addLabeledComponent(ScXmlSdkBundle.message("settings.includePaths", File.pathSeparator), _includePaths)
						  .addLabeledComponent(ScXmlSdkBundle.message("run.port"), _tracePort)
						  .addLabeledComponent(ScXmlSdkBundle.message("run.token"), _token)
						  .addLabeledComponent(ScXmlSdkBundle.message("run.arguments"), _arguments)
						  .getPanel();
	}
}
