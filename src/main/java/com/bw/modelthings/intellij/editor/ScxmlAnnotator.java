package com.bw.modelthings.intellij.editor;

import com.bw.fsm.editor.document.DocumentException;
import com.bw.fsm.editor.document.Problem;
import com.bw.fsm.editor.document.ScxmlChecker;
import com.bw.fsm.editor.document.ScxmlDocument;
import com.bw.modelthings.intellij.settings.PersistenceService;
import com.intellij.lang.annotation.AnnotationHolder;
import com.intellij.lang.annotation.ExternalAnnotator;
import com.intellij.lang.annotation.HighlightSeverity;
import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.util.TextRange;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.PsiFile;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.List;

/**
 * Shows the problems found by the checker of javaFSM in the text, e.g. unknown targets.
 */
public class ScxmlAnnotator extends ExternalAnnotator<ScxmlAnnotator.Input, List<ScxmlAnnotator.Warning>> implements DumbAware
{
	/**
	 * The content of a file.
	 *
	 * @param text         The text.
	 * @param path         The file or null if it is not stored on a disk.
	 * @param includePaths The folders to search for included files.
	 */
	public record Input(@NotNull String text, @Nullable Path path, @NotNull List<Path> includePaths)
	{
	}

	/**
	 * A problem in the text.
	 *
	 * @param range   The start tag with the problem.
	 * @param message The description.
	 */
	public record Warning(@NotNull TextRange range, @NotNull String message, @NotNull HighlightSeverity severity)
	{
	}

	@Override
	public @Nullable Input collectInformation(@NotNull PsiFile file)
	{
		VirtualFile virtualFile = file.getVirtualFile();
		if (virtualFile == null || !"scxml".equalsIgnoreCase(virtualFile.getExtension()))
		{
			return null;
		}
		return new Input(file.getText(), ScxmlGraphEditor.getPath(virtualFile), PersistenceService.getConfiguration(file.getProject())
																								  .getIncludePaths());
	}

	@Override
	public @NotNull List<Warning> doAnnotate(Input input)
	{
		try
		{
			ScxmlDocument document = input.path() == null ? new ScxmlDocument(input.text())
					: ScxmlDocument.open(input.text(), input.path(), input.includePaths());
			return ScxmlChecker.check(document)
							   .stream()
							   .map(ScxmlAnnotator::createWarning)
							   .toList();
		}
		catch (DocumentException e)
		{
			// Syntax errors are reported by the XML support of the IDE.
			return List.of();
		}
	}

	private static @NotNull Warning createWarning(@NotNull Problem problem)
	{
		var range = problem.getTextRange();
		return new Warning(new TextRange(range.start(), range.end()), problem.message(),
				// Errors prevent the start.
				problem.isError() ? HighlightSeverity.ERROR : HighlightSeverity.WARNING);
	}

	@Override
	public void apply(@NotNull PsiFile file, List<Warning> warnings, @NotNull AnnotationHolder holder)
	{
		for (Warning warning : warnings)
		{
			if (!warning.range()
						.isEmpty() && warning.range()
											 .getEndOffset() <= file.getTextLength())
			{
				holder.newAnnotation(warning.severity(), warning.message())
					  .range(warning.range())
					  .create();
			}
		}
	}
}
