package com.bw.modelthings.intellij;

import com.intellij.ide.FileIconProvider;
import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vfs.VirtualFile;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.Icon;

/**
 * SCXML files are XML files for the IDE, but have an own icon.
 */
public class ScxmlIconProvider implements FileIconProvider, DumbAware
{
	@Override
	public @Nullable Icon getIcon(@NotNull VirtualFile file, int flags, @Nullable Project project)
	{
		return !file.isDirectory() && "scxml".equalsIgnoreCase(file.getExtension()) ? Icons.SCXML : null;
	}
}
