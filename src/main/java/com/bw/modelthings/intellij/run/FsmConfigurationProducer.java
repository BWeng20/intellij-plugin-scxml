package com.bw.modelthings.intellij.run;

import com.intellij.execution.actions.ConfigurationContext;
import com.intellij.execution.actions.LazyRunConfigurationProducer;
import com.intellij.execution.configurations.ConfigurationFactory;
import com.intellij.openapi.util.Ref;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Creates run configurations from the context menu of SCXML files.
 */
public abstract class FsmConfigurationProducer extends LazyRunConfigurationProducer<FsmRunConfiguration>
{
	/**
	 * Producer for javaFSM.
	 */
	public static class Java extends FsmConfigurationProducer
	{
		/**
		 * Creates the producer. Called by the platform.
		 */
		public Java()
		{
			super(FsmRuntime.JAVA);
		}
	}

	/**
	 * Producer for ruFSM.
	 */
	public static class Rust extends FsmConfigurationProducer
	{
		/**
		 * Creates the producer. Called by the platform.
		 */
		public Rust()
		{
			super(FsmRuntime.RUST);
		}
	}

	private final FsmRuntime _runtime;

	private FsmConfigurationProducer(@NotNull FsmRuntime runtime)
	{
		_runtime = runtime;
	}

	@Override
	public @NotNull ConfigurationFactory getConfigurationFactory()
	{
		return FsmConfigurationType.getFactory(_runtime);
	}

	private static @Nullable String getFile(@NotNull ConfigurationContext context)
	{
		PsiElement element = context.getPsiLocation();
		PsiFile psiFile = element == null ? null : element.getContainingFile();
		VirtualFile file = psiFile == null ? null : psiFile.getVirtualFile();
		return file != null && "scxml".equalsIgnoreCase(file.getExtension()) ? file.getPath() : null;
	}

	@Override
	protected boolean setupConfigurationFromContext(@NotNull FsmRunConfiguration configuration, @NotNull ConfigurationContext context,
													@NotNull Ref<PsiElement> sourceElement)
	{
		String file = getFile(context);
		if (file == null)
		{
			return false;
		}
		configuration.getOptions()
					 .setFile(file);
		configuration.setGeneratedName();
		return true;
	}

	@Override
	public boolean isConfigurationFromContext(@NotNull FsmRunConfiguration configuration, @NotNull ConfigurationContext context)
	{
		return configuration.getRuntime() == _runtime && configuration.getOptions()
																	  .getFile()
																	  .equals(getFile(context));
	}
}
