package com.bw.modelthings.intellij.run;

import com.bw.modelthings.intellij.ScXmlSdkBundle;
import com.intellij.execution.Executor;
import com.intellij.execution.configurations.ConfigurationFactory;
import com.intellij.execution.configurations.LocatableConfigurationBase;
import com.intellij.execution.configurations.RunProfileState;
import com.intellij.execution.configurations.RuntimeConfigurationError;
import com.intellij.execution.configurations.RuntimeConfigurationException;
import com.intellij.execution.runners.ExecutionEnvironment;
import com.intellij.openapi.options.SettingsEditor;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.io.FileUtilRt;
import com.intellij.util.PathUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.util.regex.Pattern;

/**
 * Executes an FSM in an own process. Without a file, the process waits for FSMs that are started by the trace window.
 */
public class FsmRunConfiguration extends LocatableConfigurationBase<FsmRunOptions>
{
	/**
	 * Both runtimes accept the same names.
	 */
	private static final Pattern RUN_NAME = Pattern.compile("[\\p{L}\\p{N}_.-]*");

	private final FsmRuntime _runtime;

	FsmRunConfiguration(@NotNull Project project, @NotNull ConfigurationFactory factory, @NotNull FsmRuntime runtime)
	{
		super(project, factory, runtime.getTitle());
		_runtime = runtime;
	}

	/**
	 * Gets the program that executes the FSM.
	 */
	public @NotNull FsmRuntime getRuntime()
	{
		return _runtime;
	}

	@Override
	public @NotNull FsmRunOptions getOptions()
	{
		return (FsmRunOptions) super.getOptions();
	}

	@Override
	public @NotNull SettingsEditor<FsmRunConfiguration> getConfigurationEditor()
	{
		return new FsmSettingsEditor(getProject());
	}

	@Override
	public void checkConfiguration() throws RuntimeConfigurationException
	{
		String file = getOptions().getFile();
		if (!file.isBlank() && !new File(file).isFile())
		{
			throw new RuntimeConfigurationError(ScXmlSdkBundle.message("run.error.file", file));
		}
		String name = getOptions().getRunName();
		if (!RUN_NAME.matcher(name)
					 .matches())
		{
			throw new RuntimeConfigurationError(ScXmlSdkBundle.message("run.error.name", name));
		}
	}

	@Override
	public @Nullable String suggestedName()
	{
		String file = getOptions().getFile();
		return file.isBlank() ? _runtime.getTitle()
				: FileUtilRt.getNameWithoutExtension(PathUtil.getFileName(file)) + " (" + _runtime.getTitle() + ")";
	}

	@Override
	public @NotNull RunProfileState getState(@NotNull Executor executor, @NotNull ExecutionEnvironment environment)
	{
		return new FsmRunState(environment, this);
	}
}
