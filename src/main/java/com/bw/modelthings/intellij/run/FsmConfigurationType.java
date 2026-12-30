package com.bw.modelthings.intellij.run;

import com.bw.modelthings.intellij.Icons;
import com.bw.modelthings.intellij.ScXmlSdkBundle;
import com.intellij.execution.configurations.ConfigurationFactory;
import com.intellij.execution.configurations.ConfigurationTypeBase;
import com.intellij.execution.configurations.ConfigurationTypeUtil;
import com.intellij.execution.configurations.RunConfiguration;
import com.intellij.openapi.components.BaseState;
import com.intellij.openapi.project.Project;
import org.jetbrains.annotations.NotNull;

/**
 * The type of the run configurations for FSMs, with one factory for each runtime.
 */
public class FsmConfigurationType extends ConfigurationTypeBase
{
	/**
	 * Creates the type. Called by the platform.
	 */
	public FsmConfigurationType()
	{
		super("ScxmlFsm", ScXmlSdkBundle.message("run.type"), ScXmlSdkBundle.message("run.type.description"), Icons.STATE_MACHINE);
		for (FsmRuntime runtime : FsmRuntime.values())
		{
			addFactory(new Factory(this, runtime));
		}
	}

	/**
	 * Gets the factory for a runtime.
	 */
	public static @NotNull ConfigurationFactory getFactory(@NotNull FsmRuntime runtime)
	{
		return ConfigurationTypeUtil.findConfigurationType(FsmConfigurationType.class)
									.getConfigurationFactories()[runtime.ordinal()];
	}

	private static final class Factory extends ConfigurationFactory
	{
		private final FsmRuntime _runtime;

		private Factory(@NotNull FsmConfigurationType type, @NotNull FsmRuntime runtime)
		{
			super(type);
			_runtime = runtime;
		}

		@Override
		public @NotNull String getId()
		{
			return _runtime.getTitle();
		}

		@Override
		public @NotNull String getName()
		{
			return _runtime.getTitle();
		}

		@Override
		public @NotNull RunConfiguration createTemplateConfiguration(@NotNull Project project)
		{
			return new FsmRunConfiguration(project, this, _runtime);
		}

		@Override
		public @NotNull Class<? extends BaseState> getOptionsClass()
		{
			return FsmRunOptions.class;
		}
	}
}
