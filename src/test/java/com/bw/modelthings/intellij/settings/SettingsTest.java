package com.bw.modelthings.intellij.settings;

import com.intellij.configurationStore.XmlSerializer;
import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory;
import com.intellij.openapi.util.JDOMUtil;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import com.intellij.ui.components.fields.ExtendableTextField;
import com.intellij.util.ui.UIUtil;
import org.jdom.Element;

import java.io.File;
import java.util.List;

/**
 * Checks where the settings are stored.
 */
public class SettingsTest extends BasePlatformTestCase
{
	@Override
	protected void tearDown() throws Exception
	{
		try
		{
			getProject().getService(PersistenceService.class)
						.loadState(new Configuration());
			RuntimeSettings.getInstance()
						   .loadState(new RuntimeSettings());
		}
		catch (Throwable e)
		{
			addSuppressedException(e);
		}
		finally
		{
			super.tearDown();
		}
	}

	private static String store(Object settings)
	{
		Element element = XmlSerializer.serialize(settings);
		return element == null ? "" : JDOMUtil.write(element);
	}

	public void testProgramsAreNotStoredInProject()
	{
		ProjectSettingsConfigurable settings = new ProjectSettingsConfigurable(getProject());
		List<PathField> fields = UIUtil.findComponentsOfType(settings.createComponent(), PathField.class);
		settings.reset();
		assertFalse(settings.isModified());
		// The order of the user interface
		List<String> values = List.of("includes", "rust", "java", "home");
		assertSize(values.size(), fields);
		for (int i = 0; i < fields.size(); ++i)
		{
			// The button is part of the text field.
			assertNotEmpty(((ExtendableTextField) fields.get(i)
														.getTextField()).getExtensions());
			fields.get(i)
				  .setText(values.get(i));
			assertTrue(settings.isModified());
			settings.apply();
			assertFalse(settings.isModified());
		}
		String project = store(PersistenceService.getConfiguration(getProject()));
		String computer = store(RuntimeSettings.getInstance());
		assertTrue(project, project.contains("includes"));
		assertFalse(computer, computer.contains("includes"));
		for (String value : values.subList(1, 4))
		{
			assertFalse(project, project.contains(value));
			assertTrue(computer, computer.contains(value));
		}

		ProjectSettingsConfigurable other = new ProjectSettingsConfigurable(getProject());
		List<PathField> otherFields = UIUtil.findComponentsOfType(other.createComponent(), PathField.class);
		other.reset();
		assertEquals(values, otherFields.stream()
										.map(PathField::getText)
										.toList());
	}

	public void testSelectedPathsAreAdded()
	{
		PathField list = new PathField(getProject(), FileChooserDescriptorFactory.createSingleFolderDescriptor(), true);
		list.addPath("a");
		list.addPath("b");
		list.addPath("a");
		assertEquals("a" + File.pathSeparator + "b", list.getText());
		list.setText("a" + File.pathSeparator);
		list.addPath("b");
		assertEquals("a" + File.pathSeparator + "b", list.getText());

		PathField single = new PathField(getProject(), FileChooserDescriptorFactory.createSingleFolderDescriptor(), false);
		single.addPath("a");
		single.addPath("b");
		assertEquals("b", single.getText());
	}
}
