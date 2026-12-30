package com.bw.modelthings.intellij.editor;

import com.intellij.openapi.fileEditor.FileEditor;
import com.intellij.openapi.fileEditor.FileEditorPolicy;
import com.intellij.openapi.fileEditor.FileEditorProvider;
import com.intellij.openapi.fileEditor.TextEditor;
import com.intellij.openapi.fileEditor.TextEditorWithPreview;
import com.intellij.openapi.fileEditor.impl.text.TextEditorProvider;
import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vfs.VirtualFile;
import org.jetbrains.annotations.NonNls;
import org.jetbrains.annotations.NotNull;

/**
 * Editor provider that accepts files with extension "scxml". Shows text and diagram side by side.
 */
public class ScxmlEditorProvider implements FileEditorProvider, DumbAware
{
	/**
	 * Creates a new editor provider.
	 */
	public ScxmlEditorProvider()
	{

	}

	@Override
	public boolean accept(@NotNull Project project, @NotNull VirtualFile file)
	{
		return "scxml".equalsIgnoreCase(file.getExtension())
				&& TextEditorProvider.getInstance()
									 .accept(project, file);
	}

	@Override
	public @NotNull FileEditor createEditor(@NotNull Project project, @NotNull VirtualFile file)
	{
		TextEditor textEditor = (TextEditor) TextEditorProvider.getInstance()
															   .createEditor(project, file);
		ScxmlGraphEditor graphEditor = new ScxmlGraphEditor(project, file, textEditor.getEditor());
		return new TextEditorWithPreview(textEditor, graphEditor, "SCXML",
				TextEditorWithPreview.Layout.SHOW_EDITOR_AND_PREVIEW);
	}

	@Override
	public @NotNull @NonNls String getEditorTypeId()
	{
		return "scxml-editor";
	}

	@Override
	public @NotNull FileEditorPolicy getPolicy()
	{
		return FileEditorPolicy.HIDE_DEFAULT_EDITOR;
	}
}
