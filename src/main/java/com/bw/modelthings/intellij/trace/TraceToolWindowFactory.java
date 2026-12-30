package com.bw.modelthings.intellij.trace;

import com.bw.modelthings.intellij.ScXmlSdkBundle;
import com.intellij.icons.AllIcons;
import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.project.DumbAwareAction;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowFactory;
import com.intellij.openapi.wm.ex.ToolWindowEx;
import com.intellij.ui.SimpleTextAttributes;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Creates the tool window. It has one tab for each program.
 */
public class TraceToolWindowFactory implements ToolWindowFactory, DumbAware
{
	/**
	 * Id of the tool window, see plugin.xml.
	 */
	static final String ID = "FSM Trace";

	@Override
	public void createToolWindowContent(@NotNull Project project, @NotNull ToolWindow toolWindow)
	{
		TraceService service = TraceService.getInstance(project);
		toolWindow.setTitleActions(List.of(new DumbAwareAction(ScXmlSdkBundle.message("trace.connect"),
				ScXmlSdkBundle.message("trace.connect.description"), AllIcons.General.Add)
		{
			@Override
			public void actionPerformed(@NotNull AnActionEvent e)
			{
				service.showConnection(null);
			}

			@Override
			public @NotNull ActionUpdateThread getActionUpdateThread()
			{
				return ActionUpdateThread.EDT;
			}
		}));
		if (toolWindow instanceof ToolWindowEx window)
		{
			window.getEmptyText()
				  .setText(ScXmlSdkBundle.message("trace.empty"))
				  .appendLine(ScXmlSdkBundle.message("trace.connect"), SimpleTextAttributes.LINK_PLAIN_ATTRIBUTES,
						  e -> service.showConnection(null));
		}
	}
}
