package com.bw.modelthings.intellij.run;

import com.intellij.execution.ExecutionException;
import com.intellij.execution.ExecutionResult;
import com.intellij.execution.configurations.RunProfile;
import com.intellij.execution.configurations.RunProfileState;
import com.intellij.execution.configurations.RunnerSettings;
import com.intellij.execution.executors.DefaultDebugExecutor;
import com.intellij.execution.executors.DefaultRunExecutor;
import com.intellij.execution.runners.ExecutionEnvironment;
import com.intellij.execution.runners.GenericProgramRunner;
import com.intellij.execution.runners.RunContentBuilder;
import com.intellij.execution.ui.RunContentDescriptor;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Executes FSMs with "Run" and "Debug".
 */
public class FsmProgramRunner extends GenericProgramRunner<RunnerSettings>
{
	@Override
	public @NotNull String getRunnerId()
	{
		return "ScxmlFsmRunner";
	}

	@Override
	public boolean canRun(@NotNull String executorId, @NotNull RunProfile profile)
	{
		return profile instanceof FsmRunConfiguration
				&& (DefaultRunExecutor.EXECUTOR_ID.equals(executorId) || DefaultDebugExecutor.EXECUTOR_ID.equals(executorId));
	}

	@Override
	protected @Nullable RunContentDescriptor doExecute(@NotNull RunProfileState state, @NotNull ExecutionEnvironment environment)
			throws ExecutionException
	{
		FileDocumentManager.getInstance()
						   .saveAllDocuments();
		ExecutionResult result = state.execute(environment.getExecutor(), this);
		return result == null ? null : new RunContentBuilder(result, environment).showRunContent(environment.getContentToReuse());
	}
}
