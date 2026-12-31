package com.bw.modelthings.intellij.editor;

import com.bw.fsm.editor.document.StateNode;
import com.bw.fsm.editor.view.StateVisual;
import com.bw.graph.editor.GraphPane;
import com.bw.modelthings.intellij.Icons;
import com.bw.modelthings.intellij.ScXmlSdkBundle;
import com.bw.modelthings.intellij.ScxmlIconProvider;
import com.bw.modelthings.intellij.settings.Configuration;
import com.bw.modelthings.intellij.settings.PersistenceService;
import com.bw.modelthings.intellij.settings.ProjectSettingsConfigurable;
import com.intellij.codeInsight.daemon.impl.HighlightInfo;
import com.intellij.ide.FileIconProvider;
import com.intellij.lang.annotation.HighlightSeverity;
import com.intellij.openapi.actionSystem.ActionUiKind;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.DataContext;
import com.intellij.openapi.actionSystem.KeyboardShortcut;
import com.intellij.openapi.actionSystem.Presentation;
import com.intellij.openapi.actionSystem.ex.ActionUtil;
import com.intellij.openapi.command.WriteCommandAction;
import com.intellij.openapi.command.undo.UndoManager;
import com.intellij.openapi.editor.CaretModel;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.extensions.ExtensionPointName;
import com.intellij.openapi.fileEditor.FileEditorProvider;
import com.intellij.openapi.fileEditor.TextEditorWithPreview;
import com.intellij.openapi.ui.Messages;
import com.intellij.openapi.ui.TestDialog;
import com.intellij.openapi.ui.TestDialogManager;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.util.SystemInfo;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import com.intellij.ui.components.JBCheckBox;
import com.intellij.util.ui.UIUtil;

import javax.swing.JComponent;
import javax.swing.KeyStroke;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * Checks that text and diagram show the same.
 */
public class ScxmlGraphEditorTest extends BasePlatformTestCase
{
	private static final String TEXT = """
			<scxml xmlns="http://www.w3.org/2005/07/scxml" version="1.0" initial="a">
			    <!-- comment -->
			    <state id="a">
			        <transition event="e" target="b"/>
			    </state>
			    <state id="b"/>
			</scxml>
			""";

	private static final ExtensionPointName<FileEditorProvider> PROVIDERS = ExtensionPointName.create("com.intellij.fileEditorProvider");

	private TextEditorWithPreview _editor;
	private ScxmlGraphEditor _graphEditor;
	private Document _document;

	private void open(String text)
	{
		VirtualFile file = myFixture.configureByText("test.scxml", text)
									.getVirtualFile();
		// The manager of the test framework ignores all providers.
		FileEditorProvider provider = PROVIDERS.findExtensionOrFail(ScxmlEditorProvider.class);
		assertTrue(provider.accept(getProject(), file));
		_editor = assertInstanceOf(provider.createEditor(getProject(), file), TextEditorWithPreview.class);
		Disposer.register(getTestRootDisposable(), _editor);
		// The editor creates parts of its user interface later, this fails if it is already closed.
		PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue();
		_graphEditor = assertInstanceOf(_editor.getPreviewEditor(), ScxmlGraphEditor.class);
		_document = _editor.getEditor()
						   .getDocument();
	}

	private void setText(String text)
	{
		WriteCommandAction.runWriteCommandAction(getProject(), () -> _document.setText(text));
	}

	private void waitForState(String id, boolean exists)
	{
		PlatformTestUtil.waitWithEventsDispatching("State " + id,
				() -> (_graphEditor.getScxml()
								   .getState(id) != null) == exists, 10);
	}

	public void testChangeOfDiagramIsWrittenAndCanBeUndone()
	{
		open(TEXT);
		_graphEditor.getGraph()
					.showState("b");
		// The text shows the selected state.
		assertEquals(TEXT.indexOf("<state id=\"b\""), _editor.getEditor()
															 .getCaretModel()
															 .getOffset());
		_graphEditor.getGraph()
					.deleteSelected();
		String changed = _document.getText();
		assertFalse(changed, changed.contains("id=\"b\""));
		assertTrue(changed, changed.contains("<!-- comment -->"));

		UndoManager undoManager = UndoManager.getInstance(getProject());
		assertTrue(undoManager.isUndoAvailable(_editor));
		undoManager.undo(_editor);
		assertEquals(TEXT, _document.getText());
		waitForState("b", true);

		undoManager.redo(_editor);
		assertEquals(changed, _document.getText());
		waitForState("b", false);
	}

	private String getSelectedState()
	{
		return _graphEditor.getGraph()
						   .getGraphPane()
						   .getSelectedVisual() instanceof StateVisual visual ? visual.getState()
																					  .getId() : null;
	}

	public void testStateAtCaretIsSelected()
	{
		open(TEXT);
		CaretModel caret = _editor.getEditor()
								  .getCaretModel();
		int offset = TEXT.indexOf("id=\"b\"") + 4;
		caret.moveToOffset(offset);
		_graphEditor.selectAtCaret();
		assertEquals("b", getSelectedState());
		// The caret must not jump to the start of the state.
		assertEquals(offset, caret.getOffset());

		// The diagram doesn't know this text yet, so the positions are different.
		setText(TEXT.replace("<!-- comment -->", ""));
		caret.moveToOffset(TEXT.indexOf("<state id=\"a\"") + 5);
		_graphEditor.selectAtCaret();
		assertEquals("b", getSelectedState());
		_graphEditor.updateGraph();
		caret.moveToOffset(_document.getText()
									.indexOf("id=\"a\""));
		_graphEditor.selectAtCaret();
		assertEquals("a", getSelectedState());
	}

	public void testChangeOfTextIsShown()
	{
		open(TEXT);
		setText(TEXT.replace("\"b\"", "\"c\""));
		waitForState("c", true);
		assertNull(_graphEditor.getScxml()
							   .getState("b"));
	}

	public void testWrongTextKeepsDiagram()
	{
		open(TEXT);
		String wrong = TEXT.replace("</state>", "</stat");
		setText(wrong);
		_graphEditor.updateGraph();
		assertNotNull(_graphEditor.getScxml()
								  .getState("b"));
		// Must not overwrite the text.
		_graphEditor.getGraph()
					.showState("b");
		List<String> errors = new ArrayList<>();
		TestDialogManager.setTestDialog(message ->
		{
			errors.add(message);
			return Messages.OK;
		});
		Disposer.register(getTestRootDisposable(), () -> TestDialogManager.setTestDialog(TestDialog.DEFAULT));
		_graphEditor.getGraph()
					.deleteSelected();
		assertEquals(List.of(ScXmlSdkBundle.message("editor.textHasErrors")), errors);
		assertEquals(wrong, _document.getText());

		setText(TEXT.replace("\"b\"", "\"c\""));
		waitForState("c", true);
	}

	private AnActionEvent update(AnAction action)
	{
		AnActionEvent event = AnActionEvent.createEvent(action, DataContext.EMPTY_CONTEXT, null, "test", ActionUiKind.TOOLBAR, null);
		action.update(event);
		return event;
	}

	private AnAction getButton(String textKey)
	{
		return _graphEditor.getToolbar()
						   .getActions()
						   .stream()
						   .filter(action -> ScXmlSdkBundle.message(textKey)
														   .equals(action.getTemplatePresentation()
																		 .getText()))
						   .findFirst()
						   .orElseThrow();
	}

	public void testButtonsAreDisabledIfTextIsWrong()
	{
		open(TEXT);
		List<String> changes = List.of("editor.newState", "editor.delete", "editor.editContent", "editor.arrange");
		for (String key : changes)
		{
			Presentation presentation = update(getButton(key)).getPresentation();
			assertTrue(key, presentation.isEnabled());
			assertEquals(ScXmlSdkBundle.message(key + ".description"), presentation.getDescription());
		}
		setText(TEXT.replace("</state>", "</stat"));
		_graphEditor.updateGraph();
		for (String key : changes)
		{
			Presentation presentation = update(getButton(key)).getPresentation();
			assertFalse(key, presentation.isEnabled());
			// The tooltip contains the reason.
			assertEquals(ScXmlSdkBundle.message("editor.textHasErrors"), presentation.getDescription());
		}
		assertTrue(update(getButton("editor.zoomIn")).getPresentation()
													 .isEnabled());
		setText(TEXT);
		_graphEditor.updateGraph();
		assertTrue(update(getButton("editor.arrange")).getPresentation()
													  .isEnabled());
	}

	private void press(String key)
	{
		KeyboardShortcut shortcut = new KeyboardShortcut(KeyStroke.getKeyStroke(key), null);
		List<AnAction> actions = ActionUtil.getActions(_graphEditor.getGraph()
																   .getGraphPane())
										   .stream()
										   .filter(action -> List.of(action.getShortcutSet()
																		   .getShortcuts())
																 .contains(shortcut))
										   .toList();
		// Not twice, by the button and by the shortcut
		assertSize(1, actions);
		AnActionEvent event = update(actions.getFirst());
		assertTrue(event.getPresentation()
						.isEnabled());
		actions.getFirst()
			   .actionPerformed(event);
	}

	public void testShortcutsOfDiagram()
	{
		open(TEXT);
		GraphPane pane = _graphEditor.getGraph()
									 .getGraphPane();
		String modifier = SystemInfo.isMac ? "meta " : "control ";
		_graphEditor.getGraph()
					.zoom(2);
		assertFalse(pane.getViewPosition().scale() == 1);
		press(modifier + "0");
		assertEquals(1f, pane.getViewPosition().scale());
		press(modifier + "9");
		press(modifier + "NUMPAD9");
		_graphEditor.getGraph()
					.showState("b");
		press("DELETE");
		assertFalse(_document.getText()
							 .contains("id=\"b\""));
	}

	public void testIconOfFiles()
	{
		FileIconProvider provider = FileIconProvider.EP_NAME.findExtensionOrFail(ScxmlIconProvider.class);
		assertSame(Icons.SCXML, provider.getIcon(myFixture.configureByText("test.scxml", TEXT)
														  .getVirtualFile(), 0, getProject()));
		assertNull(provider.getIcon(myFixture.configureByText("test.xml", TEXT)
											 .getVirtualFile(), 0, getProject()));
	}

	public void testFileWithoutScxml()
	{
		open("");
		assertNull(_graphEditor.getScxml());
		setText(TEXT);
		PlatformTestUtil.waitWithEventsDispatching("Diagram", () -> _graphEditor.getScxml() != null, 10);
		StateNode root = _graphEditor.getScxml()
									 .getRoot();
		assertSize(2, root.getChildren());
	}

	private Object getStrokeControl()
	{
		Graphics2D g2 = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB).createGraphics();
		UIUtil.findComponentOfType(_graphEditor.getComponent(), GraphPane.class)
			  .getGraphConfiguration()
			  .initGraphics(g2);
		g2.dispose();
		return g2.getRenderingHint(RenderingHints.KEY_STROKE_CONTROL);
	}

	public void testStrokeControlCanBeChanged()
	{
		open(TEXT);
		assertEquals(RenderingHints.VALUE_STROKE_PURE, getStrokeControl());
		ProjectSettingsConfigurable settings = new ProjectSettingsConfigurable(getProject());
		try
		{
			JComponent component = settings.createComponent();
			settings.reset();
			assertFalse(settings.isModified());
			UIUtil.findComponentsOfType(component, JBCheckBox.class)
				  .stream()
				  .filter(box -> ScXmlSdkBundle.message("settings.strokeControlPure")
											   .equals(box.getText()))
				  .findFirst()
				  .orElseThrow()
				  .setSelected(false);
			assertTrue(settings.isModified());
			settings.apply();
			assertFalse(settings.isModified());
			assertEquals(RenderingHints.VALUE_STROKE_NORMALIZE, getStrokeControl());
		}
		finally
		{
			getProject().getService(PersistenceService.class)
						.loadState(new Configuration());
		}
	}

	public void testProblemsAreShownInText()
	{
		myFixture.configureByText("test.scxml", TEXT.replace("target=\"b\"", "target=\"unknown\""));
		// It prevents the start.
		List<String> errors = myFixture.doHighlighting(HighlightSeverity.ERROR)
									   .stream()
									   .map(HighlightInfo::getDescription)
									   .toList();
		assertTrue(errors.toString(), errors.stream()
											.anyMatch(text -> text != null && text.contains("unknown")));
		myFixture.configureByText("test1.scxml", TEXT.replace(" target=\"b\"", ""));
		assertEmpty(myFixture.doHighlighting(HighlightSeverity.ERROR));
		List<String> warnings = myFixture.doHighlighting(HighlightSeverity.WARNING)
										 .stream()
										 .map(HighlightInfo::getDescription)
										 .toList();
		assertTrue(warnings.toString(), warnings.stream()
												.anyMatch(text -> text != null && text.contains("reached")));
		myFixture.configureByText("test2.scxml", TEXT);
		// The schemas are found and accept the file.
		assertEmpty(myFixture.doHighlighting(HighlightSeverity.WARNING));
	}
}
