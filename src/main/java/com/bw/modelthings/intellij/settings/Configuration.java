package com.bw.modelthings.intellij.settings;

import com.bw.graph.GraphConfiguration;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * SCXML configuration.
 */
public class Configuration
{

	/**
	 * Create a new Configuration.
	 */
	public Configuration()
	{

	}

	/**
	 * Graph is shown with antialiasing if true.
	 */
	public boolean _antialiasing = true;

	/**
	 * Graph is shown with fractionalMetrics if true.
	 */
	public boolean _fractionalMetrics = true;

	/**
	 * Lines are drawn at their exact position if true, otherwise they are adjusted to the pixels.
	 */
	public boolean _strokeControlPure = true;

	/**
	 * Graph uses buffers to render elements.
	 */
	public boolean _buffered;

	/**
	 * Enables zooms by mouse-wheel if Meta/Ctrl-Key is hold.
	 */
	public boolean _zoomByMetaMouseWheelEnabled = true;

	/**
	 * Folders to search for included files, separated by the path separator of the system.
	 */
	public String _includePaths = "";

	/**
	 * The program "rufsm" or the folder of a Cargo project that contains it. Empty to search for it.
	 */
	public String _rustRuntime = "";

	/**
	 * A folder with the libraries of the javaFSM trace server. Empty to use the one of this plugin.
	 */
	public String _javaRuntime = "";

	/**
	 * Home folder of the Java version to execute javaFSM. Empty to use the one of the IDE.
	 */
	public String _javaHome = "";

	/**
	 * Gets the folders to search for included files. Illegal paths are ignored.
	 *
	 * @return The folders, possibly empty.
	 */
	public @NotNull List<Path> getIncludePaths()
	{
		return parsePaths(_includePaths);
	}

	/**
	 * Sets the options for drawing.
	 *
	 * @param graph The configuration of a diagram.
	 */
	public void applyTo(@NotNull GraphConfiguration graph)
	{
		graph.setAntialiasing(_antialiasing);
		graph.setFractionalMetrics(_fractionalMetrics);
		graph.setStrokeControlPure(_strokeControlPure);
		graph._buffered = _buffered;
		graph._zoomByMetaMouseWheelEnabled = _zoomByMetaMouseWheelEnabled;
	}

	/**
	 * Splits a list of paths. Illegal paths are ignored.
	 *
	 * @param paths The paths, separated by the path separator of the system.
	 * @return The paths, possibly empty.
	 */
	public static @NotNull List<Path> parsePaths(@NotNull String paths)
	{
		List<Path> result = new ArrayList<>();
		for (String path : paths.split(File.pathSeparator))
		{
			if (!path.isBlank())
			{
				try
				{
					result.add(Path.of(path.trim()));
				}
				catch (InvalidPathException e)
				{
					// Can only be fixed by the user.
				}
			}
		}
		return result;
	}
}
