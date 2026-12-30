package com.bw.modelthings.intellij.editor;

import com.bw.fsm.editor.document.StateNode;
import com.bw.modelthings.intellij.ScXmlSdkBundle;
import com.intellij.codeInsight.daemon.impl.HighlightInfo;
import com.intellij.lang.annotation.HighlightSeverity;
import com.intellij.openapi.command.WriteCommandAction;
import com.intellij.openapi.command.undo.UndoManager;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.fileEditor.FileEditorProvider;
import com.intellij.openapi.fileEditor.TextEditorWithPreview;
import com.intellij.openapi.ui.Messages;
import com.intellij.openapi.ui.TestDialog;
import com.intellij.openapi.ui.TestDialogManager;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;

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

	private TextEditorWithPreview _editor;
	private ScxmlGraphEditor _graphEditor;
	private Document _document;

	private void open(String text)
	{
		VirtualFile file = myFixture.configureByText("test.scxml", text)
									.getVirtualFile();
		// The manager of the test framework ignores all providers.
		FileEditorProvider provider = FileEditorProvider.EP_FILE_EDITOR_PROVIDER.findExtensionOrFail(ScxmlEditorProvider.class);
		assertTrue(provider.accept(getProject(), file));
		_editor = assertInstanceOf(provider.createEditor(getProject(), file), TextEditorWithPreview.class);
		Disposer.register(getTestRootDisposable(), _editor);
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

	public void testProblemsAreShownInText()
	{
		myFixture.configureByText("test.scxml", TEXT.replace("target=\"b\"", "target=\"unknown\""));
		List<String> warnings = myFixture.doHighlighting(HighlightSeverity.WARNING)
										 .stream()
										 .map(HighlightInfo::getDescription)
										 .toList();
		assertTrue(warnings.toString(), warnings.stream()
												.anyMatch(text -> text != null && text.contains("unknown")));
		myFixture.configureByText("test2.scxml", TEXT);
		// The schemas are found and accept the file.
		assertEmpty(myFixture.doHighlighting(HighlightSeverity.WARNING));
	}
}
