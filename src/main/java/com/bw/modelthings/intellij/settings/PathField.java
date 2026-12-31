package com.bw.modelthings.intellij.settings;

import com.intellij.openapi.fileChooser.FileChooser;
import com.intellij.openapi.fileChooser.FileChooserDescriptor;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.TextFieldWithBrowseButton;
import com.intellij.openapi.util.io.FileUtil;
import com.intellij.openapi.vfs.LocalFileSystem;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.ui.components.JBTextField;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.util.Arrays;

/**
 * Text field for a path or for a list of paths, with a button to select them.
 */
public class PathField extends TextFieldWithBrowseButton
{
	private final boolean _isList;

	/**
	 * Creates a new field.
	 *
	 * @param project    The project.
	 * @param descriptor Defines what can be selected.
	 * @param isList     If true, a selected path is added to the existing ones, separated by the path separator of the system.
	 */
	public PathField(@NotNull Project project, @NotNull FileChooserDescriptor descriptor, boolean isList)
	{
		_isList = isList;
		addActionListener(e -> FileChooser.chooseFile(descriptor, project, this, findCurrent(),
				file -> addPath(file.getPresentableUrl())));
	}

	/**
	 * Sets the text that is shown if the field is empty.
	 */
	public void setHint(@NotNull String hint)
	{
		((JBTextField) getTextField()).getEmptyText()
									  .setText(hint);
	}

	private VirtualFile findCurrent()
	{
		String path = _isList ? getText().substring(getText().lastIndexOf(File.pathSeparatorChar) + 1) : getText();
		return path.isBlank() ? null : LocalFileSystem.getInstance()
													  .findFileByPath(FileUtil.toSystemIndependentName(path.trim()));
	}

	/**
	 * Sets the path or adds it to the list.
	 */
	void addPath(@NotNull String path)
	{
		if (!_isList || getText().isBlank())
		{
			setText(path);
		}
		else if (Arrays.stream(getText().split(File.pathSeparator))
					   .noneMatch(old -> old.trim()
											.equals(path)))
		{
			setText(getText().trim() + (getText().trim()
												 .endsWith(File.pathSeparator) ? "" : File.pathSeparator) + path);
		}
	}
}
