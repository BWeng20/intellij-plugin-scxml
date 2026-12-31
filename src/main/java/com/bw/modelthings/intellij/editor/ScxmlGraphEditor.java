package com.bw.modelthings.intellij.editor;

import com.bw.fsm.editor.document.DocumentException;
import com.bw.fsm.editor.document.ScxmlChecker;
import com.bw.fsm.editor.document.ScxmlDocument;
import com.bw.fsm.editor.document.TextRange;
import com.bw.fsm.editor.view.FsmGraphPanel;
import com.bw.fsm.editor.view.ProblemList;
import com.bw.modelthings.intellij.ScXmlSdkBundle;
import com.bw.modelthings.intellij.settings.Configuration;
import com.bw.modelthings.intellij.settings.ConfigurationListener;
import com.bw.modelthings.intellij.settings.PersistenceService;
import com.intellij.icons.AllIcons;
import com.intellij.openapi.actionSystem.ActionManager;
import com.intellij.openapi.actionSystem.ActionToolbar;
import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.CustomShortcutSet;
import com.intellij.openapi.actionSystem.DefaultActionGroup;
import com.intellij.openapi.actionSystem.IdeActions;
import com.intellij.openapi.actionSystem.ShortcutSet;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.application.ModalityState;
import com.intellij.openapi.command.WriteCommandAction;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.editor.ScrollType;
import com.intellij.openapi.editor.colors.EditorColorsListener;
import com.intellij.openapi.editor.colors.EditorColorsManager;
import com.intellij.openapi.editor.colors.EditorColorsScheme;
import com.intellij.openapi.editor.event.CaretEvent;
import com.intellij.openapi.editor.event.CaretListener;
import com.intellij.openapi.editor.event.DocumentEvent;
import com.intellij.openapi.editor.event.DocumentListener;
import com.intellij.openapi.fileChooser.FileChooserFactory;
import com.intellij.openapi.fileChooser.FileSaverDescriptor;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.fileEditor.FileEditor;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.fileEditor.FileEditorState;
import com.intellij.openapi.fileEditor.TextEditorWithPreview;
import com.intellij.openapi.project.DumbAwareAction;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.Messages;
import com.intellij.openapi.util.SystemInfo;
import com.intellij.openapi.util.UserDataHolderBase;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.openapi.vfs.LocalFileSystem;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.openapi.vfs.VirtualFileWrapper;
import com.intellij.ui.EditorNotificationPanel;
import com.intellij.util.Alarm;
import com.intellij.util.messages.MessageBusConnection;
import org.jetbrains.annotations.Nls;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.beans.PropertyChangeListener;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Graphical SCXML editor. Reuses the diagram of the javaFSM editor.<br>
 * The document of the IDE is the only storage: changes of the diagram are written to it as normal commands, so they can
 * be undone by the IDE. If the text is changed by something else, the diagram is created again.
 */
public class ScxmlGraphEditor extends UserDataHolderBase implements FileEditor
{
	/**
	 * Delay until a change of the text is shown by the diagram.
	 */
	private static final int UPDATE_DELAY_MS = 300;
	private static final int CARET_DELAY_MS = 100;

	private final Project _theProject;
	private final VirtualFile _file;
	private final Document _document;

	/**
	 * The text editor that is shown beside the diagram.
	 */
	private final Editor _textEditor;

	private final JPanel _component = new JPanel(new BorderLayout());
	private final EditorNotificationPanel _errorPanel = new EditorNotificationPanel(EditorNotificationPanel.Status.Error);
	private final JLabel _status = new JLabel(" ");
	private final FsmGraphPanel _graph;
	private final ProblemList _problems;
	private final ActionToolbar _toolbar;
	private final Alarm _alarm = new Alarm(Alarm.ThreadToUse.SWING_THREAD, this);
	private final Alarm _caretAlarm = new Alarm(Alarm.ThreadToUse.SWING_THREAD, this);

	/**
	 * The content of the diagram or null if the text was never correct.
	 */
	private @Nullable ScxmlDocument _scxml;

	/**
	 * The error if the current text is not correct.
	 */
	private @Nullable String _error;

	/**
	 * True as long as a change of the diagram is written to the document.
	 */
	private boolean _isWriting;

	/**
	 * Creates a new editor.
	 *
	 * @param project    The project.
	 * @param file       The file to show.
	 * @param textEditor The text editor that is shown beside the diagram.
	 */
	public ScxmlGraphEditor(@NotNull Project project, @NotNull VirtualFile file, @NotNull Editor textEditor)
	{
		_theProject = project;
		_file = file;
		_textEditor = textEditor;
		_document = textEditor.getDocument();

		_graph = new FsmGraphPanel(new GraphListener());
		_problems = new ProblemList(_graph::show);
		_errorPanel.setVisible(false);
		_status.setBorder(BorderFactory.createEmptyBorder(2, 5, 2, 5));

		_toolbar = ActionManager.getInstance()
								.createActionToolbar("ScxmlGraphEditor", createActions(), true);
		_toolbar.setTargetComponent(_graph);

		JPanel north = new JPanel(new BorderLayout());
		north.add(_toolbar.getComponent(), BorderLayout.NORTH);
		north.add(_errorPanel, BorderLayout.SOUTH);
		JPanel south = new JPanel(new BorderLayout());
		south.add(_problems, BorderLayout.CENTER);
		south.add(_status, BorderLayout.SOUTH);
		_component.add(north, BorderLayout.NORTH);
		_component.add(_graph, BorderLayout.CENTER);
		_component.add(south, BorderLayout.SOUTH);

		_document.addDocumentListener(new DocumentListener()
		{
			@Override
			public void documentChanged(@NotNull DocumentEvent event)
			{
				if (!_isWriting)
				{
					_alarm.cancelAllRequests();
					_alarm.addRequest(() -> updateGraph(), UPDATE_DELAY_MS, ModalityState.any());
				}
			}
		}, this);

		_textEditor.getCaretModel()
				   .addCaretListener(new CaretListener()
				   {
					   @Override
					   public void caretPositionChanged(@NotNull CaretEvent event)
					   {
						   _caretAlarm.cancelAllRequests();
						   _caretAlarm.addRequest(() -> followCaret(), CARET_DELAY_MS, ModalityState.any());
					   }
				   }, this);
		MessageBusConnection projectBus = project.getMessageBus()
												 .connect(this);
		projectBus.subscribe(ConfigurationListener.TOPIC, (ConfigurationListener) this::configurationChanged);
		ApplicationManager.getApplication()
						  .getMessageBus()
						  .connect(this)
						  .subscribe(EditorColorsManager.TOPIC, (EditorColorsListener) scheme -> updateColors());

		PersistenceService.getConfiguration(project)
						  .applyTo(_graph.getGraphConfiguration());
		updateColors();
		updateGraph();
	}

	private void configurationChanged(@NotNull Configuration config)
	{
		config.applyTo(_graph.getGraphConfiguration());
		// The include paths have possibly changed.
		updateGraph();
	}

	private void updateColors()
	{
		EditorColorsScheme scheme = EditorColorsManager.getInstance()
													   .getGlobalScheme();
		_graph.setBackground(scheme.getDefaultBackground());
		_graph.setForeground(scheme.getDefaultForeground());
		_graph.getGraphPane()
			  .setBackground(scheme.getDefaultBackground());
		if (_scxml != null)
		{
			_graph.refresh();
		}
	}

	/**
	 * Shows the current text of the document. If this is not possible, the last correct diagram is kept, but it can't be
	 * changed.
	 */
	void updateGraph()
	{
		_alarm.cancelAllRequests();
		try
		{
			_scxml = parse(_document.getText());
			_error = null;
			_graph.updateDocument(_scxml);
			_problems.setProblems(ScxmlChecker.check(_scxml));
			followCaret();
		}
		catch (DocumentException e)
		{
			_error = e.getMessage();
			_errorPanel.setText(StringUtil.shortenTextWithEllipsis(StringUtil.join(StringUtil.splitByLines(_error), " "), 300, 0));
		}
		_errorPanel.setVisible(_error != null);
		// Without any document, there is nothing to show.
		_graph.setVisible(_scxml != null);
		_toolbar.updateActionsAsync();
		_component.revalidate();
	}

	/**
	 * Selects the element at the caret, but only if the user works with the text. Changes of the diagram also move the caret.
	 */
	private void followCaret()
	{
		if (!_textEditor.isDisposed() && _textEditor.getContentComponent()
													.hasFocus())
		{
			selectAtCaret();
		}
	}

	/**
	 * Selects the state or transition at the caret. Ignored as long as the diagram doesn't show the current text.
	 */
	void selectAtCaret()
	{
		if (_scxml != null && _error == null && _document.getText()
														 .equals(_scxml.getText()))
		{
			_graph.selectAt(_textEditor.getCaretModel()
									   .getOffset());
		}
	}

	private @NotNull ScxmlDocument parse(@NotNull String text) throws DocumentException
	{
		Path path = getPath(_file);
		return path == null ? new ScxmlDocument(text)
				: ScxmlDocument.open(text, path, PersistenceService.getConfiguration(_theProject)
																   .getIncludePaths());
	}

	/**
	 * Gets the path of a file or null if it is not stored on a disk, e.g. an old version from the history.
	 */
	static @Nullable Path getPath(@NotNull VirtualFile file)
	{
		return file.isInLocalFileSystem() ? file.getFileSystem()
												.getNioPath(file) : null;
	}

	/**
	 * Writes a change of the diagram to the document of the IDE. Only the changed part is replaced, so the caret and all
	 * markers outside of it stay where they are.
	 */
	private void writeDocument()
	{
		String newText = _scxml.getText();
		CharSequence oldText = _document.getImmutableCharSequence();
		int start = StringUtil.commonPrefixLength(oldText, newText);
		int maxEnd = Math.min(oldText.length(), newText.length()) - start;
		int end = 0;
		while (end < maxEnd && oldText.charAt(oldText.length() - 1 - end) == newText.charAt(newText.length() - 1 - end))
		{
			++end;
		}
		int oldEnd = oldText.length() - end;
		String replacement = newText.substring(start, newText.length() - end);
		_isWriting = true;
		try
		{
			WriteCommandAction.runWriteCommandAction(_theProject, ScXmlSdkBundle.message("command.changeDiagram"), null,
					() -> _document.replaceString(start, oldEnd, replacement));
		}
		finally
		{
			_isWriting = false;
		}
		_problems.setProblems(ScxmlChecker.check(_scxml));
	}

	/**
	 * Gets the diagram.
	 */
	@NotNull FsmGraphPanel getGraph()
	{
		return _graph;
	}

	/**
	 * Gets the content of the diagram or null if the text was never correct.
	 */
	@NotNull ActionToolbar getToolbar()
	{
		return _toolbar;
	}

	@Nullable ScxmlDocument getScxml()
	{
		return _scxml;
	}

	private final class GraphListener implements FsmGraphPanel.Listener
	{
		@Override
		public void documentChanged()
		{
			_status.setText(" ");
			writeDocument();
		}

		@Override
		public void message(@NotNull String message)
		{
			_status.setText(message);
		}

		@Override
		public void showError(@NotNull Component parent, @NotNull String message)
		{
			Messages.showErrorDialog(parent, message, ScXmlSdkBundle.message("editor.name"));
		}

		@Override
		public void openIncludedFile(@NotNull Path path, @Nullable String stateId)
		{
			VirtualFile file = LocalFileSystem.getInstance()
											  .refreshAndFindFileByNioFile(path);
			if (file == null)
			{
				message(ScXmlSdkBundle.message("editor.fileNotFound", path));
				return;
			}
			for (FileEditor editor : FileEditorManager.getInstance(_theProject)
													  .openFile(file, true))
			{
				if (stateId != null && editor instanceof TextEditorWithPreview split
						&& split.getPreviewEditor() instanceof ScxmlGraphEditor graphEditor
						&& graphEditor._scxml != null)
				{
					graphEditor._graph.showState(stateId);
				}
			}
		}

		@Override
		public @Nullable String getReadOnlyReason()
		{
			if (_error != null)
			{
				return ScXmlSdkBundle.message("editor.textHasErrors");
			}
			if (!_document.getImmutableCharSequence()
						  .toString()
						  .equals(_scxml.getText()))
			{
				// The change is based on an old state, it would remove the last changes of the text.
				ApplicationManager.getApplication()
								  .invokeLater(ScxmlGraphEditor.this::updateGraph, ModalityState.any(),
										  o -> !isValid());
				return ScXmlSdkBundle.message("editor.textHasChanged");
			}
			return FileDocumentManager.getInstance()
									  .requestWriting(_document, _theProject)
					? null : ScXmlSdkBundle.message("editor.readOnly");
		}

		@Override
		public void elementSelected(@NotNull TextRange range)
		{
			if (range.start() <= _document.getTextLength() && !_textEditor.isDisposed())
			{
				_textEditor.getCaretModel()
						   .moveToOffset(range.start());
				_textEditor.getScrollingModel()
						   .scrollToCaret(ScrollType.MAKE_VISIBLE);
			}
		}
	}

	private @NotNull DefaultActionGroup createActions()
	{
		DefaultActionGroup group = new DefaultActionGroup();
		addAction(group, "editor.newState", AllIcons.General.Add, null, true, _graph::addState);
		addAction(group, "editor.delete", AllIcons.General.Remove, getShortcuts(IdeActions.ACTION_DELETE), true, _graph::deleteSelected);
		addAction(group, "editor.editContent", AllIcons.Actions.Edit, null, true, _graph::editContent);
		addAction(group, "editor.arrange", AllIcons.Graph.Layout, null, true, _graph::arrangeStates);
		group.addSeparator();
		addAction(group, "editor.zoomIn", AllIcons.General.ZoomIn, getShortcuts(IdeActions.ACTION_EXPAND_REGION), false,
				() -> _graph.zoom(1));
		addAction(group, "editor.zoomOut", AllIcons.General.ZoomOut, getShortcuts(IdeActions.ACTION_COLLAPSE_REGION), false,
				() -> _graph.zoom(-1));
		addAction(group, "editor.originalSize", AllIcons.General.ActualZoom, getDigitShortcuts(0), false, _graph::resetZoom);
		addAction(group, "editor.fit", AllIcons.General.FitContent, getDigitShortcuts(9), false, _graph::fitToWindow);
		group.addSeparator();
		addAction(group, "editor.exportSvg", AllIcons.ToolbarDecorator.Export, null, false, this::exportSvg);

		// These have no button, only the shortcuts of the IDE.
		registerShortcut(getShortcuts(IdeActions.ACTION_COPY), _graph::copy);
		registerShortcut(getShortcuts(IdeActions.ACTION_PASTE), _graph::paste);
		registerShortcut(getShortcuts(IdeActions.ACTION_SELECT_ALL), _graph::selectAll);
		return group;
	}

	/**
	 * @param shortcutAction The action of the IDE whose shortcut is used if the diagram has the focus, null for none.
	 */
	private static @NotNull ShortcutSet getShortcuts(@NotNull String action)
	{
		return ActionManager.getInstance()
							.getAction(action)
							.getShortcutSet();
	}

	/**
	 * Gets Ctrl or Meta with a digit. The IDE uses these for bookmarks, they still work outside of the diagram.
	 */
	private static @NotNull ShortcutSet getDigitShortcuts(int digit)
	{
		String modifier = SystemInfo.isMac ? "meta " : "control ";
		return CustomShortcutSet.fromString(modifier + digit, modifier + "NUMPAD" + digit);
	}

	/**
	 * Adds a button.
	 *
	 * @param isChange True if the command changes the file, so it is not possible as long as the text has errors.
	 */
	private void addAction(@NotNull DefaultActionGroup group, @NotNull String textKey, @NotNull Icon icon,
						   @Nullable ShortcutSet shortcuts, boolean isChange, @NotNull Runnable command)
	{
		AnAction action = new GraphAction(ScXmlSdkBundle.message(textKey), ScXmlSdkBundle.message(textKey + ".description"), icon,
				isChange, command);
		group.add(action);
		if (shortcuts != null)
		{
			// Only shown by the tooltip.
			action.setShortcutSet(shortcuts);
			registerShortcut(shortcuts, command);
		}
	}

	/**
	 * Shortcuts are also handled if a change is not possible: the user gets the reason, and the IDE doesn't use them for the text.
	 */
	private void registerShortcut(@NotNull ShortcutSet shortcuts, @NotNull Runnable command)
	{
		new GraphAction("", "", null, false, command).registerCustomShortcutSet(shortcuts, _graph.getGraphPane(), this);
	}

	private final class GraphAction extends DumbAwareAction
	{
		private final Runnable _command;
		private final String _description;
		private final boolean _isChange;

		private GraphAction(@NotNull String text, @NotNull String description, @Nullable Icon icon, boolean isChange,
							@NotNull Runnable command)
		{
			super(text, description, icon);
			_command = command;
			_description = description;
			_isChange = isChange;
		}

		@Override
		public void actionPerformed(@NotNull AnActionEvent e)
		{
			_command.run();
		}

		@Override
		public void update(@NotNull AnActionEvent e)
		{
			boolean isBlocked = _isChange && _error != null;
			e.getPresentation()
			 .setEnabled(_scxml != null && !isBlocked);
			e.getPresentation()
			 .setDescription(isBlocked ? ScXmlSdkBundle.message("editor.textHasErrors") : _description);
		}

		@Override
		public @NotNull ActionUpdateThread getActionUpdateThread()
		{
			return ActionUpdateThread.EDT;
		}
	}

	private void exportSvg()
	{
		String state = _graph.getLevel()
							 .getDisplayName();
		VirtualFileWrapper target = FileChooserFactory.getInstance()
													  .createSaveFileDialog(new FileSaverDescriptor(
															  ScXmlSdkBundle.message("editor.exportSvg"),
															  ScXmlSdkBundle.message("editor.exportSvg.description"), "svg"), _component)
													  .save(_file.getParent(), (state.isEmpty() ? _file.getNameWithoutExtension() : state) + ".svg");
		if (target != null)
		{
			try
			{
				Files.writeString(target.getFile()
										.toPath(), _graph.toSvg(), StandardCharsets.UTF_8);
				_status.setText(ScXmlSdkBundle.message("editor.exportSvg.done", target.getFile()));
				LocalFileSystem.getInstance()
							   .refreshIoFiles(List.of(target.getFile()));
			}
			catch (IOException e)
			{
				Messages.showErrorDialog(_component, e.toString(), ScXmlSdkBundle.message("editor.exportSvg"));
			}
		}
	}

	@Override
	public @NotNull JComponent getComponent()
	{
		return _component;
	}

	@Override
	public @NotNull JComponent getPreferredFocusedComponent()
	{
		return _graph.getGraphPane();
	}

	@Override
	public @Nls(capitalization = Nls.Capitalization.Title) @NotNull String getName()
	{
		return ScXmlSdkBundle.message("editor.name");
	}

	/**
	 * Included files have possibly changed as long as this editor was not visible.
	 */
	@Override
	public void selectNotify()
	{
		updateGraph();
	}

	@Override
	public void setState(@NotNull FileEditorState state)
	{
	}

	@Override
	public boolean isModified()
	{
		// The document is handled by the text editor.
		return false;
	}

	@Override
	public boolean isValid()
	{
		return _file.isValid() && !_textEditor.isDisposed();
	}

	@Override
	public void addPropertyChangeListener(@NotNull PropertyChangeListener listener)
	{
	}

	@Override
	public void removePropertyChangeListener(@NotNull PropertyChangeListener listener)
	{
	}

	@Override
	public @NotNull VirtualFile getFile()
	{
		return _file;
	}

	@Override
	public void dispose()
	{
	}
}
