package com.bw.modelthings.intellij.trace;

import com.bw.fsm.ui.DiagramPanel;
import com.bw.fsm.ui.TraceClient;
import com.bw.modelthings.intellij.ScXmlSdkBundle;
import com.bw.modelthings.intellij.settings.ConfigurationListener;
import com.bw.modelthings.intellij.settings.PersistenceService;
import com.intellij.icons.AllIcons;
import com.intellij.execution.Executor;
import com.intellij.execution.process.BaseProcessHandler;
import com.intellij.execution.process.ProcessEvent;
import com.intellij.execution.process.ProcessHandler;
import com.intellij.execution.process.ProcessListener;
import com.intellij.execution.ui.RunContentManager;
import com.intellij.ide.util.PropertiesComponent;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.actionSystem.ActionManager;
import com.intellij.openapi.actionSystem.ActionToolbar;
import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.DefaultActionGroup;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.application.ModalityState;
import com.intellij.openapi.editor.colors.EditorColorsManager;
import com.intellij.openapi.editor.colors.EditorColorsScheme;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.project.DumbAwareAction;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.SimpleToolWindowPanel;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.ui.EditorNotificationPanel;
import com.intellij.ui.JBColor;
import com.intellij.ui.components.JBScrollPane;
import com.intellij.util.ui.JBUI;
import com.intellij.util.ui.UIUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.Icon;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.plaf.basic.BasicSplitPaneDivider;
import javax.swing.plaf.basic.BasicSplitPaneUI;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Rectangle;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/**
 * Shows the sessions of one program.
 */
class TracePanel extends SimpleToolWindowPanel implements Disposable
{
	/**
	 * Remembers the last selected view for new windows.
	 */
	private static final String EDITOR_LAYOUT_KEY = "com.bw.modelthings.trace.editorLayout";

	private final Project _theProject;
	private final TraceClient _client;
	private final @Nullable ProcessHandler _process;
	private final @Nullable Path _file;
	private final String _runName;
	private final JPanel _notification = new JPanel(new BorderLayout());

	/**
	 * Creates a new panel.
	 *
	 * @param project      The project.
	 * @param process      The process if it was started by the IDE. Without it, the user has to enter the address.
	 * @param file         The file to start or null to use the one of the current editor.
	 * @param runName      The name of the run if a file is started, can be empty.
	 * @param includePaths The folders to search for included files.
	 */
	TracePanel(@NotNull Project project, @Nullable ProcessHandler process, @Nullable Path file, @NotNull String runName,
			   @NotNull List<Path> includePaths)
	{
		super(false, true);
		_theProject = project;
		_process = process;
		_file = file;
		_runName = runName;
		_client = new TraceClient(process == null);
		_client.setIncludePaths(includePaths);
		PropertiesComponent properties = PropertiesComponent.getInstance(project);
		DiagramPanel diagram = _client.getDiagram();
		diagram.setEditorLayout(properties.getBoolean(EDITOR_LAYOUT_KEY));
		diagram.addPropertyChangeListener(DiagramPanel.EDITOR_LAYOUT,
				e -> properties.setValue(EDITOR_LAYOUT_KEY, diagram.isEditorLayout()));
		updateDiagram();
		ApplicationManager.getApplication()
						  .getMessageBus()
						  .connect(this)
						  .subscribe(EditorColorsManager.TOPIC, scheme -> updateDiagram());
		project.getMessageBus()
			   .connect(this)
			   .subscribe(ConfigurationListener.TOPIC, (ConfigurationListener) config -> updateDiagram());

		DefaultActionGroup actions = new DefaultActionGroup();
		actions.add(new TraceAction("trace.start", AllIcons.Actions.Restart, this::startFile,
				() -> _client.isReady() && getFileToStart() != null)
		{
			@Override
			public void update(@NotNull AnActionEvent e)
			{
				super.update(e);
				Path fileToStart = getFileToStart();
				e.getPresentation()
				 .setDescription(fileToStart == null ? ScXmlSdkBundle.message("trace.start.noFile")
						 : ScXmlSdkBundle.message("trace.start.description", fileToStart.getFileName()));
			}
		});
		if (process != null)
		{
			actions.add(new TraceAction("trace.stop", AllIcons.Actions.Suspend, process::destroyProcess,
					() -> !process.isProcessTerminated() && !process.isProcessTerminating()));
		}
		ActionToolbar toolbar = ActionManager.getInstance()
											 .createActionToolbar("ScxmlTrace", actions, false);
		toolbar.setTargetComponent(this);
		setToolbar(toolbar.getComponent());

		for (JSplitPane split : UIUtil.findComponentsOfType(_client, JSplitPane.class))
		{
			split.setUI(new SplitPaneUI());
			split.setBorder(JBUI.Borders.empty());
			split.setDividerSize(JBUI.scale(5));
		}
		JBScrollPane scrollPane = new JBScrollPane(new ClientView(_client));
		scrollPane.setBorder(JBUI.Borders.empty());
		JPanel content = new JPanel(new BorderLayout());
		content.add(_notification, BorderLayout.NORTH);
		content.add(scrollPane, BorderLayout.CENTER);
		setContent(content);
	}

	/**
	 * Closes the connection as soon as the process has ended and shows the reason.
	 *
	 * @param executor The executor that has started the process, used to find its console.
	 */
	void watchProcess(@NotNull Executor executor)
	{
		Objects.requireNonNull(_process)
			   .addProcessListener(new ProcessListener()
			   {
				   private volatile boolean _isStopped;

				   @Override
				   public void processWillTerminate(@NotNull ProcessEvent event, boolean willBeDestroyed)
				   {
					   // The parameter is also true if the process has ended by itself.
					   _isStopped = event.getProcessHandler() instanceof BaseProcessHandler<?> handler && handler.getProcess()
																												 .isAlive();
				   }

				   @Override
				   public void processTerminated(@NotNull ProcessEvent event)
				   {
					   ApplicationManager.getApplication()
										 .invokeLater(() -> processEnded(executor, _isStopped, event.getExitCode()), ModalityState.any());
				   }
			   }, this);
	}

	private void processEnded(@NotNull Executor executor, boolean isStopped, int exitCode)
	{
		_client.disconnect();
		boolean isError = !isStopped && exitCode != 0;
		EditorNotificationPanel panel = new EditorNotificationPanel(isError ? EditorNotificationPanel.Status.Error
				: EditorNotificationPanel.Status.Info);
		panel.setText(isStopped ? ScXmlSdkBundle.message("trace.ended.stopped")
				: isError ? ScXmlSdkBundle.message("trace.ended.error", String.valueOf(exitCode)) : ScXmlSdkBundle.message("trace.ended"));
		panel.createActionLabel(ScXmlSdkBundle.message("trace.showConsole"), () ->
		{
			RunContentManager manager = RunContentManager.getInstance(_theProject);
			if (manager.findContentDescriptor(executor, _process) == null)
			{
				panel.setText(ScXmlSdkBundle.message("trace.noConsole"));
			}
			else
			{
				manager.toFrontRunContent(executor, _process);
			}
		});
		_notification.removeAll();
		_notification.add(panel, BorderLayout.CENTER);
		_notification.revalidate();
	}

	/**
	 * Uses the same colors and options as the graphical editor.
	 */
	private void updateDiagram()
	{
		DiagramPanel diagram = _client.getDiagram();
		EditorColorsScheme scheme = EditorColorsManager.getInstance()
													   .getGlobalScheme();
		diagram.getGraphConfigurations()
			   .forEach(PersistenceService.getConfiguration(_theProject)::applyTo);
		diagram.setColors(scheme.getDefaultForeground(), scheme.getDefaultBackground(), TraceColorsPage.getActiveColor());
	}

	/**
	 * Gets the user interface of javaFSM.
	 */
	@NotNull TraceClient getClient()
	{
		return _client;
	}

	@Nullable ProcessHandler getProcess()
	{
		return _process;
	}

	/**
	 * Gets the file to start.
	 *
	 * @return null if there is none.
	 */
	private @Nullable Path getFileToStart()
	{
		if (_file != null)
		{
			return _file;
		}
		for (VirtualFile file : FileEditorManager.getInstance(_theProject)
												 .getSelectedFiles())
		{
			if ("scxml".equalsIgnoreCase(file.getExtension()) && file.isInLocalFileSystem())
			{
				return file.getFileSystem()
						   .getNioPath(file);
			}
		}
		return null;
	}

	/**
	 * Uploads the current version of the file and starts it. A running version is replaced.
	 */
	void startFile()
	{
		Path file = getFileToStart();
		if (file != null)
		{
			FileDocumentManager.getInstance()
							   .saveAllDocuments();
			_client.uploadAndStart(file, _runName, "");
		}
	}

	@Override
	public void dispose()
	{
		_client.disconnect();
	}

	private static class TraceAction extends DumbAwareAction
	{
		private final Runnable _command;
		private final BooleanSupplier _isEnabled;

		private TraceAction(@NotNull String textKey, @NotNull Icon icon, @NotNull Runnable command, @NotNull BooleanSupplier isEnabled)
		{
			super(ScXmlSdkBundle.message(textKey), ScXmlSdkBundle.message(textKey + ".description", ""), icon);
			_command = command;
			_isEnabled = isEnabled;
		}

		@Override
		public void actionPerformed(@NotNull AnActionEvent e)
		{
			_command.run();
		}

		@Override
		public void update(@NotNull AnActionEvent e)
		{
			e.getPresentation()
			 .setEnabled(_isEnabled.getAsBoolean());
		}

		@Override
		public @NotNull ActionUpdateThread getActionUpdateThread()
		{
			return ActionUpdateThread.EDT;
		}
	}

	/**
	 * Uses the available space as long as all controls are visible, otherwise it is scrolled.
	 */
	private static final class ClientView extends JPanel implements Scrollable
	{
		private final TraceClient _client;

		private ClientView(@NotNull TraceClient client)
		{
			super(new BorderLayout());
			_client = client;
			add(client, BorderLayout.CENTER);
		}

		@Override
		public Dimension getPreferredSize()
		{
			return _client.getMinimumSize();
		}

		@Override
		public Dimension getPreferredScrollableViewportSize()
		{
			return getPreferredSize();
		}

		@Override
		public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction)
		{
			return JBUI.scale(20);
		}

		@Override
		public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction)
		{
			return orientation == SwingConstants.VERTICAL ? visibleRect.height : visibleRect.width;
		}

		@Override
		public boolean getScrollableTracksViewportWidth()
		{
			return getParent().getWidth() >= getPreferredSize().width;
		}

		@Override
		public boolean getScrollableTracksViewportHeight()
		{
			return getParent().getHeight() >= getPreferredSize().height;
		}
	}

	/**
	 * The default of the IDE has bright dividers.
	 */
	private static final class SplitPaneUI extends BasicSplitPaneUI
	{
		@Override
		public BasicSplitPaneDivider createDefaultDivider()
		{
			BasicSplitPaneDivider divider = new BasicSplitPaneDivider(this)
			{
				@Override
				public void paint(Graphics g)
				{
					g.setColor(JBColor.border());
					if (orientation == JSplitPane.HORIZONTAL_SPLIT)
					{
						g.fillRect(getWidth() / 2, 0, 1, getHeight());
					}
					else
					{
						g.fillRect(0, getHeight() / 2, getWidth(), 1);
					}
				}
			};
			divider.setBorder(JBUI.Borders.empty());
			return divider;
		}
	}
}
