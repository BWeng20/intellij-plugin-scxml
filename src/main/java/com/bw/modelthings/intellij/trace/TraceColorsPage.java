package com.bw.modelthings.intellij.trace;

import com.bw.modelthings.intellij.Icons;
import com.bw.modelthings.intellij.ScXmlSdkBundle;
import com.intellij.openapi.editor.colors.ColorKey;
import com.intellij.openapi.editor.colors.EditorColorsManager;
import com.intellij.openapi.editor.colors.TextAttributesKey;
import com.intellij.openapi.fileTypes.PlainSyntaxHighlighter;
import com.intellij.openapi.fileTypes.SyntaxHighlighter;
import com.intellij.openapi.options.colors.AttributesDescriptor;
import com.intellij.openapi.options.colors.ColorDescriptor;
import com.intellij.openapi.options.colors.ColorSettingsPage;
import com.intellij.ui.JBColor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.Icon;
import java.awt.Color;
import java.util.Map;

/**
 * Colors of the trace window, part of the color scheme of the editor.
 */
public class TraceColorsPage implements ColorSettingsPage
{
	/**
	 * Active states and transitions. The defaults are the same as in javaFSM.
	 */
	static final ColorKey ACTIVE = ColorKey.createColorKey("SCXML_TRACE_ACTIVE", new JBColor(0x1a7f37, 0x5fd47e));

	/**
	 * Gets the current color of active states and transitions.
	 *
	 * @return null to use the default of javaFSM.
	 */
	static @Nullable Color getActiveColor()
	{
		return EditorColorsManager.getInstance()
								  .getGlobalScheme()
								  .getColor(ACTIVE);
	}

	@Override
	public @NotNull String getDisplayName()
	{
		return ScXmlSdkBundle.message("colors.name");
	}

	@Override
	public @NotNull Icon getIcon()
	{
		return Icons.SCXML;
	}

	@Override
	public ColorDescriptor @NotNull [] getColorDescriptors()
	{
		return new ColorDescriptor[]{
				new ColorDescriptor(ScXmlSdkBundle.message("colors.active"), ACTIVE, ColorDescriptor.Kind.FOREGROUND)
		};
	}

	@Override
	public AttributesDescriptor @NotNull [] getAttributeDescriptors()
	{
		return new AttributesDescriptor[0];
	}

	@Override
	public @NotNull SyntaxHighlighter getHighlighter()
	{
		return new PlainSyntaxHighlighter();
	}

	@Override
	public @NotNull String getDemoText()
	{
		return ScXmlSdkBundle.message("colors.description");
	}

	@Override
	public @Nullable Map<String, TextAttributesKey> getAdditionalHighlightingTagToDescriptorMap()
	{
		return null;
	}
}
