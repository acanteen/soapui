/*
 * SoapUI, Copyright (C) 2004-2022 SmartBear Software
 *
 * Licensed under the EUPL, Version 1.1 or - as soon as they will be approved by the European Commission - subsequent
 * versions of the EUPL (the "Licence");
 * You may not use this work except in compliance with the Licence.
 * You may obtain a copy of the Licence at:
 *
 * http://ec.europa.eu/idabc/eupl
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the Licence is
 * distributed on an "AS IS" basis, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the Licence for the specific language governing permissions and limitations under the Licence.
 */

package com.eviware.soapui.ui.desktop.standalone;

import com.eviware.soapui.support.ui.ModernTheme;

import com.eviware.soapui.SoapUI;
import com.eviware.soapui.model.ModelItem;
import com.eviware.soapui.model.PanelBuilder;
import com.eviware.soapui.model.util.PanelBuilderRegistry;
import com.eviware.soapui.model.workspace.Workspace;
import com.eviware.soapui.support.UISupport;
import com.eviware.soapui.support.action.swing.ActionList;
import com.eviware.soapui.support.action.swing.DefaultActionList;
import com.eviware.soapui.support.components.JComponentInspector;
import com.eviware.soapui.support.components.JInspectorPanel;
import com.eviware.soapui.support.components.JInspectorPanelFactory;
import com.eviware.soapui.ui.desktop.AbstractSoapUIDesktop;
import com.eviware.soapui.ui.desktop.DesktopPanel;
import com.eviware.soapui.ui.desktop.SoapUIDesktop;
import com.formdev.flatlaf.FlatClientProperties;

import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Font;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;

/**
 * Modern IntelliJ/Postman-style tabbed workspace desktop for SoapUI.
 */
public class StandaloneDesktop extends AbstractSoapUIDesktop {
    private static final String CARD_EMPTY = "empty";
    private static final String CARD_TABS = "tabs";

    private JPanel workspaceContainer;
    private CardLayout workspaceCards;
    private JTabbedPane tabbedPane;

    private final Map<ModelItem, DesktopPanel> modelItemToPanelMap = new LinkedHashMap<>();
    private final Map<Component, DesktopPanel> componentToPanelMap = new LinkedHashMap<>();
    private final DesktopPanelPropertyChangeListener desktopPanelPropertyChangeListener = new DesktopPanelPropertyChangeListener();
    private final ActionList actions;

    private DesktopPanel currentPanel;

    private final CloseCurrentAction closeCurrentAction = new CloseCurrentAction();
    private final CloseOtherAction closeOtherAction = new CloseOtherAction();
    private final CloseAllAction closeAllAction = new CloseAllAction();

    private boolean transferring;

    private JInspectorPanel inspector;
    private JPanel inspectorPanel;

    public StandaloneDesktop(Workspace workspace) {
        super(workspace);

        buildUI();

        actions = new DefaultActionList("Desktop");
        actions.addAction(closeCurrentAction);
        actions.addAction(closeOtherAction);
        actions.addAction(closeAllAction);

        enableWindowActions();
    }

    private void enableWindowActions() {
        int count = tabbedPane.getTabCount();
        closeCurrentAction.setEnabled(currentPanel != null && count > 0);
        closeOtherAction.setEnabled(currentPanel != null && count > 1);
        closeAllAction.setEnabled(count > 0);
    }

    private void buildUI() {
        workspaceCards = new CardLayout();
        workspaceContainer = new JPanel(workspaceCards);
        workspaceContainer.setBorder(BorderFactory.createEmptyBorder());

        JPanel emptyPanel = new JPanel(new BorderLayout());
        JLabel emptyLabel = new JLabel("Select a project, API, or request from the Navigator to begin", SwingConstants.CENTER);
        emptyLabel.setFont(emptyLabel.getFont().deriveFont(Font.PLAIN, 14f));
        // secondary text rather than a disabled label: the disabled grey is too faint on the light background
        emptyLabel.setForeground(ModernTheme.adaptive(ModernTheme::getHintColor));
        emptyPanel.add(emptyLabel, BorderLayout.CENTER);

        tabbedPane = new JTabbedPane(JTabbedPane.TOP, JTabbedPane.SCROLL_TAB_LAYOUT);
        tabbedPane.putClientProperty(FlatClientProperties.TABBED_PANE_TAB_CLOSABLE, true);
        tabbedPane.putClientProperty(FlatClientProperties.TABBED_PANE_TAB_CLOSE_TOOLTIPTEXT, "Close");
        tabbedPane.putClientProperty(FlatClientProperties.TABBED_PANE_SHOW_TAB_SEPARATORS, true);
        tabbedPane.putClientProperty(FlatClientProperties.TABBED_PANE_TAB_CLOSE_CALLBACK,
                (IntConsumer) this::closeTabAt);

        tabbedPane.addChangeListener(e -> {
            Component selected = tabbedPane.getSelectedComponent();
            DesktopPanel nextPanel = selected != null ? componentToPanelMap.get(selected) : null;
            if (nextPanel != currentPanel) {
                currentPanel = nextPanel;
                if (currentPanel != null) {
                    fireDesktopPanelSelected(currentPanel);
                }
            }
            enableWindowActions();
        });

        workspaceContainer.add(emptyPanel, CARD_EMPTY);
        workspaceContainer.add(tabbedPane, CARD_TABS);
        workspaceCards.show(workspaceContainer, CARD_EMPTY);

        inspector = JInspectorPanelFactory.build(workspaceContainer, SwingConstants.RIGHT);
        inspectorPanel = new JPanel(new BorderLayout());
        inspector.addInspector(new JComponentInspector<>(inspectorPanel, "Inspector", "Object Inspector", true));
        inspector.setDefaultDividerLocation(0.75f);
    }

    private void updateWorkspaceCard() {
        workspaceCards.show(workspaceContainer, tabbedPane.getTabCount() > 0 ? CARD_TABS : CARD_EMPTY);
    }

    private void closeTabAt(int index) {
        if (index < 0 || index >= tabbedPane.getTabCount()) {
            return;
        }
        Component comp = tabbedPane.getComponentAt(index);
        DesktopPanel desktopPanel = componentToPanelMap.get(comp);
        if (desktopPanel != null) {
            closeDesktopPanel(desktopPanel);
        }
    }

    @Override
    public JComponent getDesktopComponent() {
        return inspector.getComponent();
    }

    @Override
    public void showInspector(JComponent component) {
        inspectorPanel.removeAll();
        inspectorPanel.add(component, BorderLayout.CENTER);
        inspectorPanel.revalidate();
        inspectorPanel.repaint();
        inspector.setCurrentInspector("Inspector");
    }

    @Override
    public boolean closeDesktopPanel(DesktopPanel desktopPanel) {
        if (desktopPanel == null) {
            return false;
        }
        try {
            if (!transferring && !desktopPanel.onClose(true)) {
                return false;
            }

            desktopPanel.removePropertyChangeListener(desktopPanelPropertyChangeListener);

            if (desktopPanel.getModelItem() != null) {
                modelItemToPanelMap.remove(desktopPanel.getModelItem());
            }

            JComponent comp = desktopPanel.getComponent();
            componentToPanelMap.remove(comp);
            int idx = tabbedPane.indexOfComponent(comp);
            if (idx != -1) {
                tabbedPane.removeTabAt(idx);
            }

            if (currentPanel == desktopPanel) {
                Component selected = tabbedPane.getSelectedComponent();
                currentPanel = selected != null ? componentToPanelMap.get(selected) : null;
            }

            if (!transferring) {
                fireDesktopPanelClosed(desktopPanel);
            }

            updateWorkspaceCard();
            return true;
        } finally {
            enableWindowActions();
        }
    }

    @Override
    public boolean hasDesktopPanel(ModelItem modelItem) {
        return modelItemToPanelMap.containsKey(modelItem);
    }

    @Override
    public DesktopPanel showDesktopPanel(ModelItem modelItem) {
        PanelBuilder<ModelItem> panelBuilder = PanelBuilderRegistry.getPanelBuilder(modelItem);
        if (modelItemToPanelMap.containsKey(modelItem)) {
            DesktopPanel existing = modelItemToPanelMap.get(modelItem);
            tabbedPane.setSelectedComponent(existing.getComponent());
            currentPanel = existing;
            existing.getComponent().requestFocusInWindow();
        } else if (panelBuilder != null && panelBuilder.hasDesktopPanel()) {
            DesktopPanel desktopPanel = panelBuilder.buildDesktopPanel(modelItem);
            if (desktopPanel == null) {
                return null;
            }
            addAndSelectPanel(modelItem, desktopPanel);
        } else {
            Toolkit.getDefaultToolkit().beep();
        }

        enableWindowActions();
        return currentPanel;
    }

    @Override
    public DesktopPanel showDesktopPanel(DesktopPanel desktopPanel) {
        if (desktopPanel == null) {
            return null;
        }
        JComponent comp = desktopPanel.getComponent();
        if (componentToPanelMap.containsKey(comp)) {
            tabbedPane.setSelectedComponent(comp);
            currentPanel = desktopPanel;
        } else {
            addAndSelectPanel(desktopPanel.getModelItem(), desktopPanel);
        }

        enableWindowActions();
        return desktopPanel;
    }

    private void addAndSelectPanel(ModelItem modelItem, DesktopPanel desktopPanel) {
        desktopPanel.addPropertyChangeListener(desktopPanelPropertyChangeListener);

        JComponent panel = desktopPanel.getComponent();
        if (modelItem != null) {
            modelItemToPanelMap.put(modelItem, desktopPanel);
        }
        componentToPanelMap.put(panel, desktopPanel);

        tabbedPane.addTab(desktopPanel.getTitle(), desktopPanel.getIcon(), panel, desktopPanel.getDescription());
        updateWorkspaceCard();
        tabbedPane.setSelectedComponent(panel);

        fireDesktopPanelCreated(desktopPanel);
        currentPanel = desktopPanel;
        panel.requestFocusInWindow();
    }

    @Override
    public boolean closeDesktopPanel(ModelItem modelItem) {
        DesktopPanel panel = modelItemToPanelMap.get(modelItem);
        return panel != null && closeDesktopPanel(panel);
    }

    public DesktopPanel getCurrentPanel() {
        return currentPanel;
    }

    @Override
    public ActionList getActions() {
        return actions;
    }

    @Override
    public DesktopPanel[] getDesktopPanels() {
        return componentToPanelMap.values().toArray(new DesktopPanel[0]);
    }

    @Override
    public DesktopPanel getDesktopPanel(ModelItem modelItem) {
        return modelItemToPanelMap.get(modelItem);
    }

    @Override
    public void transferTo(SoapUIDesktop newDesktop) {
        transferring = true;
        try {
            List<DesktopPanel> values = new ArrayList<>(componentToPanelMap.values());
            for (DesktopPanel desktopPanel : values) {
                closeDesktopPanel(desktopPanel);
                newDesktop.showDesktopPanel(desktopPanel);
            }
        } finally {
            transferring = false;
        }
    }

    @Override
    public boolean closeAll() {
        List<DesktopPanel> panels = new ArrayList<>(componentToPanelMap.values());
        for (DesktopPanel panel : panels) {
            closeDesktopPanel(panel);
        }
        enableWindowActions();
        return true;
    }

    @Override
    public void minimize(DesktopPanel desktopPanel) {
        // Tabbed workspace does not minimize individual tabs
    }

    @Override
    public void maximize(DesktopPanel desktopPanel) {
        if (desktopPanel != null && componentToPanelMap.containsKey(desktopPanel.getComponent())) {
            tabbedPane.setSelectedComponent(desktopPanel.getComponent());
        }
    }

    public class CloseCurrentAction extends AbstractAction {
        public CloseCurrentAction() {
            super("Close Current");
            putValue(Action.SHORT_DESCRIPTION, "Closes the current tab");
            putValue(Action.ACCELERATOR_KEY, UISupport.getKeyStroke("menu F4"));
        }

        @Override
        public void actionPerformed(ActionEvent e) {
            if (currentPanel != null) {
                closeDesktopPanel(currentPanel);
            }
        }
    }

    public class CloseOtherAction extends AbstractAction {
        public CloseOtherAction() {
            super("Close Others");
            putValue(Action.SHORT_DESCRIPTION, "Closes all tabs except the current one");
            putValue(Action.ACCELERATOR_KEY, UISupport.getKeyStroke("menu alt O"));
        }

        @Override
        public void actionPerformed(ActionEvent e) {
            if (currentPanel == null) {
                return;
            }
            List<DesktopPanel> panels = new ArrayList<>(componentToPanelMap.values());
            for (DesktopPanel panel : panels) {
                if (panel != currentPanel) {
                    closeDesktopPanel(panel);
                }
            }
        }
    }

    public class CloseAllAction extends AbstractAction {
        public CloseAllAction() {
            super("Close All");
            putValue(Action.SHORT_DESCRIPTION, "Closes all tabs");
            putValue(Action.ACCELERATOR_KEY, UISupport.getKeyStroke("menu alt L"));
        }

        @Override
        public void actionPerformed(ActionEvent e) {
            closeAll();
        }
    }

    private class DesktopPanelPropertyChangeListener implements PropertyChangeListener {
        @Override
        public void propertyChange(PropertyChangeEvent evt) {
            DesktopPanel desktopPanel = (DesktopPanel) evt.getSource();
            int idx = tabbedPane.indexOfComponent(desktopPanel.getComponent());
            if (idx != -1) {
                if (DesktopPanel.TITLE_PROPERTY.equals(evt.getPropertyName())) {
                    tabbedPane.setTitleAt(idx, desktopPanel.getTitle());
                } else if (DesktopPanel.ICON_PROPERTY.equals(evt.getPropertyName())) {
                    tabbedPane.setIconAt(idx, desktopPanel.getIcon());
                }
            }
        }
    }
}
