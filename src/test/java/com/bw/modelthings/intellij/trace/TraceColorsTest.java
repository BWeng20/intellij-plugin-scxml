package com.bw.modelthings.intellij.trace;

import com.bw.fsm.ui.DiagramPanel;
import com.bw.fsm.ui.chart.ChartPane;
import com.bw.fsm.ui.chart.ChartState;
import com.bw.fsm.ui.chart.StateChart;
import com.bw.graph.GraphConfiguration;
import com.bw.modelthings.intellij.settings.Configuration;
import com.bw.modelthings.intellij.settings.ConfigurationListener;
import com.bw.modelthings.intellij.settings.PersistenceService;
import com.intellij.openapi.editor.HighlighterColors;
import com.intellij.openapi.editor.colors.EditorColorsManager;
import com.intellij.openapi.editor.colors.EditorColorsScheme;
import com.intellij.openapi.editor.colors.impl.EditorColorsManagerImpl;
import com.intellij.openapi.editor.markup.TextAttributes;
import com.intellij.openapi.options.colors.ColorSettingsPage;
import com.intellij.openapi.util.Disposer;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import com.intellij.util.ui.UIUtil;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.List;

/**
 * Checks that the trace window uses the colors of the color scheme.
 */
public class TraceColorsTest extends BasePlatformTestCase
{
	private static boolean contains(ChartPane chart, Color color)
	{
		Dimension size = chart.getPreferredSize();
		chart.setSize(size);
		BufferedImage image = new BufferedImage(size.width, size.height, BufferedImage.TYPE_INT_RGB);
		Graphics2D g2 = image.createGraphics();
		chart.paint(g2);
		g2.dispose();
		for (int y = 0; y < size.height; ++y)
		{
			for (int x = 0; x < size.width; ++x)
			{
				if (image.getRGB(x, y) == color.getRGB())
				{
					return true;
				}
			}
		}
		return false;
	}

	/**
	 * Listeners are called later if another scheme is selected.
	 */
	private static void waitForColor(ChartPane chart, Color color)
	{
		PlatformTestUtil.waitWithEventsDispatching("Color " + color, () -> contains(chart, color), 10);
	}

	public void testPageIsAvailable()
	{
		TraceColorsPage page = ColorSettingsPage.EP_NAME.findExtensionOrFail(TraceColorsPage.class);
		assertEquals(1, page.getColorDescriptors().length);
		assertFalse(page.getDisplayName()
						.isBlank());
		assertFalse(page.getDemoText()
						.isBlank());
	}

	public void testOpenWindowUsesChangedColor()
	{
		EditorColorsManager manager = EditorColorsManager.getInstance();
		EditorColorsScheme original = manager.getGlobalScheme();
		Color defaultColor = TraceColorsPage.getActiveColor();
		assertNotNull(defaultColor);

		TracePanel panel = new TracePanel(getProject(), null, null, "", List.of());
		Disposer.register(getTestRootDisposable(), panel);
		ChartPane chart = UIUtil.findComponentOfType(panel.getClient(), ChartPane.class);
		assertNotNull(chart);
		chart.setChart(new StateChart(List.of(new ChartState("a", ChartState.Kind.STATE, List.of())), List.of()));
		assertFalse(contains(chart, defaultColor));
		chart.setActive(List.of("a"), List.of());
		assertTrue(contains(chart, defaultColor));

		EditorColorsScheme changed = (EditorColorsScheme) original.clone();
		changed.setColor(TraceColorsPage.ACTIVE, Color.MAGENTA);
		changed.setAttributes(HighlighterColors.TEXT, new TextAttributes(Color.YELLOW, Color.BLUE, null, null, Font.PLAIN));
		try
		{
			manager.setGlobalScheme(changed);
			waitForColor(chart, Color.MAGENTA);
			assertFalse(contains(chart, defaultColor));
			// The other colors are the same as in the editor.
			assertTrue(contains(chart, Color.BLUE));
			assertEquals(Color.YELLOW, chart.getForeground());

			// The settings change the current scheme.
			changed.setColor(TraceColorsPage.ACTIVE, Color.CYAN);
			((EditorColorsManagerImpl) manager).schemeChangedOrSwitched(null);
			waitForColor(chart, Color.CYAN);
		}
		finally
		{
			manager.setGlobalScheme(original);
		}
		waitForColor(chart, defaultColor);
	}

	public void testOpenWindowUsesDrawingOptions()
	{
		TracePanel panel = new TracePanel(getProject(), null, null, "", List.of());
		Disposer.register(getTestRootDisposable(), panel);
		List<GraphConfiguration> graphs = panel.getClient()
											   .getDiagram()
											   .getGraphConfigurations();
		assertEquals(2, graphs.size());
		graphs.forEach(graph -> assertEquals(RenderingHints.VALUE_STROKE_PURE, getStrokeControl(graph)));

		Configuration configuration = PersistenceService.getConfiguration(getProject());
		configuration._strokeControlPure = false;
		try
		{
			getProject().getMessageBus()
						.syncPublisher(ConfigurationListener.TOPIC)
						.configurationChanged(configuration);
			graphs.forEach(graph -> assertEquals(RenderingHints.VALUE_STROKE_NORMALIZE, getStrokeControl(graph)));
		}
		finally
		{
			configuration._strokeControlPure = true;
		}
	}

	public void testSelectedViewIsRemembered()
	{
		assertFalse(createDiagram().isEditorLayout());
		createDiagram().setEditorLayout(true);
		DiagramPanel diagram = createDiagram();
		assertTrue(diagram.isEditorLayout());
		diagram.setEditorLayout(false);
		assertFalse(createDiagram().isEditorLayout());
	}

	private DiagramPanel createDiagram()
	{
		TracePanel panel = new TracePanel(getProject(), null, null, "", List.of());
		Disposer.register(getTestRootDisposable(), panel);
		return panel.getClient()
					.getDiagram();
	}

	private static Object getStrokeControl(GraphConfiguration graph)
	{
		Graphics2D g2 = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB).createGraphics();
		graph.initGraphics(g2);
		g2.dispose();
		return g2.getRenderingHint(RenderingHints.KEY_STROKE_CONTROL);
	}
}
