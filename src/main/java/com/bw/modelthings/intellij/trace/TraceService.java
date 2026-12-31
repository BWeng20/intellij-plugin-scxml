package com.bw.modelthings.intellij.trace;

import com.bw.modelthings.intellij.ScXmlSdkBundle;
import com.bw.modelthings.intellij.settings.PersistenceService;
import com.intellij.execution.process.ProcessEvent;
import com.intellij.execution.process.ProcessHandler;
import com.intellij.execution.process.ProcessListener;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.application.ModalityState;
import com.intellij.openapi.components.Service;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowManager;
import com.intellij.ui.content.Content;
import com.intellij.ui.content.ContentFactory;
import com.intellij.ui.content.ContentManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.List;

/**
 * Manages the connections to running programs with FSMs.
 */
@Service(Service.Level.PROJECT)
public final class TraceService
{
	private final Project _theProject;

	/**
	 * Creates the service. Called by the platform.
	 *
	 * @param project The project.
	 */
	public TraceService(@NotNull Project project)
	{
		_theProject = project;
	}

	/**
	 * Gets the service of a project.
	 */
	public static @NotNull TraceService getInstance(@NotNull Project project)
	{
		return project.getService(TraceService.class);
	}

	/**
	 * Shows a program that was started by the IDE. Waits until its trace server is ready.
	 *
	 * @param name         The name to show.
	 * @param address      The address of the trace server.
	 * @param token        The token to log in, can be empty.
	 * @param process      The process.
	 * @param file         The SCXML file or null.
	 * @param includePaths The folders used by the program to search for included files.
	 * @param startsClient True if the file has to be started by the client, false if the program does it itself.
	 */
	public void showProcess(@NotNull String name, @NotNull String address, @NotNull String token, @NotNull ProcessHandler process,
							@Nullable Path file, @NotNull List<Path> includePaths, boolean startsClient)
	{
		TracePanel panel = new TracePanel(_theProject, process, file, includePaths);
		process.addProcessListener(new ProcessListener()
		{
			@Override
			public void processTerminated(@NotNull ProcessEvent event)
			{
				ApplicationManager.getApplication()
								  .invokeLater(panel.getClient()::disconnect, ModalityState.any());
			}
		});
		show(name, panel);
		// The client calls the listener directly by Swing, but documents can only be saved in a context of the IDE.
		Runnable starter = () -> ApplicationManager.getApplication()
												   .invokeLater(panel::startFile);
		panel.getClient()
			 .connectWhenAvailable(address, token, startsClient && file != null ? starter : null);
	}

	/**
	 * Adds a tab where the user can connect to any running program.
	 *
	 * @param address The address to connect to or null if the user has to enter it.
	 */
	public void showConnection(@Nullable String address)
	{
		TracePanel panel = new TracePanel(_theProject, null, null, PersistenceService.getConfiguration(_theProject)
																				  .getIncludePaths());
		show(ScXmlSdkBundle.message("trace.connection"), panel);
		if (address != null)
		{
			panel.getClient()
				 .connect(address);
		}
	}

	private void show(@NotNull String name, @NotNull TracePanel panel)
	{
		ToolWindow toolWindow = ToolWindowManager.getInstance(_theProject)
												 .getToolWindow(TraceToolWindowFactory.ID);
		if (toolWindow == null)
		{
			throw new IllegalStateException("Tool window " + TraceToolWindowFactory.ID + " is missing");
		}
		ContentManager manager = toolWindow.getContentManager();
		// Tabs of older processes with the same name are not needed anymore.
		for (Content old : manager.getContents())
		{
			if (!old.isPinned() && name.equals(old.getDisplayName()) && old.getComponent() instanceof TracePanel oldPanel
					&& oldPanel.getProcess() != null && oldPanel.getProcess()
																.isProcessTerminated())
			{
				manager.removeContent(old, true);
			}
		}
		Content content = ContentFactory.getInstance()
										.createContent(panel, name, false);
		content.setCloseable(true);
		content.setDisposer(panel);
		manager.addContent(content);
		manager.setSelectedContent(content);
		toolWindow.show();
	}
}
