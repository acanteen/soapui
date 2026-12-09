# SoapUI UI/UX Modernization — Change Guide

This document summarizes the UI/UX modernization changes made on top of SoapUI `5.10.2-SNAPSHOT` (`next` branch). The update replaces SoapUI's legacy JGoodies/Metal Look & Feel and MDI window desktop with a unified FlatLaf Dark/Light design system, a tabbed workspace, and a Postman-style REST request/response workflow.

---

## High-Level Summary

1. **Unified Modern Theme Engine (`Dark` / `Light`)**:
   - Introduced FlatLaf `3.5.4` via a centralized [`ModernTheme`](soapui/src/main/java/com/eviware/soapui/support/ui/ModernTheme.java) manager (defaulting to `Dark`, persisted in user `Preferences`).
   - Removed legacy `PlasticXPLookAndFeel` / `SkyBluer` / `SoapUITheme` initialization and the hardcoded white `UIManager` overrides in `SoapUI.setBackgroundsToWhite()`.
   - Added a live **View > Theme** switcher (`Dark` / `Light`) that updates all Swing components and open `RSyntaxTextArea` / `RTextScrollPane` code editors without restarting.
2. **Tabbed Desktop Workspace**:
   - Rewrote `StandaloneDesktop` from an MDI `JDesktopPane` / `JInternalFrame` layout to a full-bleed scrollable `JTabbedPane` with FlatLaf closable tabs and an empty-state prompt when no tabs are open.
3. **Postman-Style REST Request & Response UX**:
   - Moved the REST **Send** button inline to the right of the Endpoint bar as a primary blue action button with visible text (`"Send"`).
   - Color-coded HTTP methods (`GET`, `POST`, `PUT`, `DELETE`, `PATCH`) in the method dropdown.
   - Replaced the cramped vertical 50/50 split in `HttpRequestContentView` with full-height **`Body` | `Params (N)`** tabs (`Body` selected by default for requests with bodies, `Params` otherwise).
   - Added a two-row REST request Body toolbar (**Beautify**, **Auto-Format**, **Collapse All**, **Expand All**, **Wrap**) plus paste/load JSON auto-formatting via Jackson `JsonUtil`.
   - Fixed JSON syntax highlighting (`SYNTAX_STYLE_JAVASCRIPT` instead of XML), enabled gutter code folding + line numbers, and added **Pretty / Raw**, **Collapse All**, **Expand All**, **Wrap**, and **Copy** controls to `JsonResponseView`.
4. **Endpoint Explorer Dark Theme**:
   - Added dark CSS rules and `?theme=dark` / `?theme=light` query parameter switching to the Endpoint Explorer HTML/JavaFX WebView starter page.
5. **Global Removal of Hardcoded White Backgrounds & Custom Metal UIs**:
   - Stripped legacy `setBackground(Color.WHITE)` overrides, white `paintComponent` fills, and custom `VerticalMetalTabbedPaneUI` / `VerticalWindowsTabbedPaneUI` workarounds across 30+ Swing panels, toolbars, tables, graphs, status bars, and XML editors so Dark and Light themes render uniformly.
6. **Startup Page Disabled by Default**:
   - Removed the automatic `showStarterPage()` launch during `SoapUIRunner.run()` (still accessible manually from the Help menu) and updated `DefaultSoapUICore` defaults.

---

## Detailed Changes by Area

### 1. Build & Dependencies
- [`pom.xml`](pom.xml): Added `<flatlaf.version>3.5.4</flatlaf.version>`.
- [`soapui/pom.xml`](soapui/pom.xml): Added `com.formdev:flatlaf:${flatlaf.version}` dependency.

### 2. Theme System, Shell & Startup Behavior
- [`soapui/src/main/java/com/eviware/soapui/support/ui/ModernTheme.java`](soapui/src/main/java/com/eviware/soapui/support/ui/ModernTheme.java) *(new)*:
  - Defines `ThemeMode.DARK` (`"Dark"`) and `ThemeMode.LIGHT` (`"Light"`), persisted under `soapui.modern.theme.v3`.
  - Configures `FlatDarculaLaf` / `FlatIntelliJLaf` and shared design tokens (rounded 8px control arcs, pill scrollbars/progress bars, JetBrains Blue focus accent `#3574F0`, underlined 30px tabs, 5px splitters, `Segoe UI` 13pt UI font, `JetBrains Mono` / `Cascadia Code` / `Consolas` 13pt code font).
  - Provides `styleCodeEditor(RSyntaxTextArea)`, `styleCodeScrollPane(RTextScrollPane)`, `refreshOpenEditors(Component)`, and `getMethodColor(String)`.
- [`soapui/src/main/java/com/eviware/soapui/SoapUI.java`](soapui/src/main/java/com/eviware/soapui/SoapUI.java):
  - Calls `ModernTheme.init()` in `main()` and removes `setBackgroundsToWhite()` and `UIManager.put("ToggleButton.select", Color.WHITE)`.
  - Adds **View > Theme** (`buildViewMenu()`) for live Dark/Light switching.
  - Cleans up the main menu bar and toolbar (FlatLaf `PLACEHOLDER_TEXT` `"Search forum..."` on `searchField`, replaced `RoundButton` on **Endpoint Explorer** with a `ModernTheme.ACCENT_BLUE` `JButton`).
  - Removes automatic `showStarterPage()` invocation from `SoapUIRunner.run()`.
- [`soapui/src/main/java/com/eviware/soapui/StandaloneSoapUICore.java`](soapui/src/main/java/com/eviware/soapui/StandaloneSoapUICore.java):
  - Replaces legacy JGoodies `PlasticXPLookAndFeel` / `SkyBluer` / `SoapUITheme` / system L&F setup in `initSoapUILookAndFeel()` with `ModernTheme.init()`.
- [`soapui/src/main/java/com/eviware/soapui/DefaultSoapUICore.java`](soapui/src/main/java/com/eviware/soapui/DefaultSoapUICore.java):
  - Changed `UISettings.SHOW_STARTUP_PAGE` defaults from `true` to `false`.

### 3. Tabbed Workspace
- [`soapui/src/main/java/com/eviware/soapui/ui/desktop/standalone/StandaloneDesktop.java`](soapui/src/main/java/com/eviware/soapui/ui/desktop/standalone/StandaloneDesktop.java):
  - Replaced `JDesktopPane` / `JInternalFrame` MDI window management with a `CardLayout` workspace switching between an empty-state placeholder and a `JTabbedPane` with FlatLaf closable tabs (`TABBED_PANE_TAB_CLOSABLE`, `TABBED_PANE_TAB_CLOSE_CALLBACK`, `TABBED_PANE_SHOW_TAB_SEPARATORS`).

### 4. REST Request/Response UX & Code Folding
- [`soapui/src/main/java/com/eviware/soapui/impl/rest/panels/request/AbstractRestRequestDesktopPanel.java`](soapui/src/main/java/com/eviware/soapui/impl/rest/panels/request/AbstractRestRequestDesktopPanel.java):
  - Repositioned `submitButton` after the Endpoint/Resource/Params toolbar items, styled as a blue `"Send"` button (`setHideActionText(false)`, bold white text, `ModernTheme.ACCENT_BLUE`, `addFixed`).
- [`soapui/src/main/java/com/eviware/soapui/impl/rest/panels/request/RestRequestDesktopPanel.java`](soapui/src/main/java/com/eviware/soapui/impl/rest/panels/request/RestRequestDesktopPanel.java):
  - Added bold, theme-aware method color rendering via `ModernTheme.getMethodColor` and widened the method selector panel (`90–100px`).
- [`soapui/src/main/java/com/eviware/soapui/impl/support/http/HttpRequestContentView.java`](soapui/src/main/java/com/eviware/soapui/impl/support/http/HttpRequestContentView.java):
  - Replaced the vertical `JSplitPane` with `JTabbedPane` tabs (`Body` and `Params` / `Params (N)`).
  - Switched the request body container to `RTextScrollPane` with line numbers and fold indicators enabled (`ModernTheme.styleCodeScrollPane`).
  - Added `autoFormatJson` (enabled by default) backed by Jackson `JsonUtil.format` for initial load and XML-to-JSON conversions.
- [`soapui/src/main/java/com/eviware/soapui/impl/rest/panels/request/views/content/RestRequestContentView.java`](soapui/src/main/java/com/eviware/soapui/impl/rest/panels/request/views/content/RestRequestContentView.java):
  - Upgraded the Body toolbar to two rows: request media-type/recreate/query controls on row 1, and **Beautify**, **Auto-Format**, **Collapse All**, **Expand All**, and **Wrap** on row 2.
  - Added a `DocumentListener` to automatically format valid pasted JSON when **Auto-Format** is checked.
- [`soapui/src/main/java/com/eviware/soapui/impl/rest/panels/request/views/json/JsonResponseView.java`](soapui/src/main/java/com/eviware/soapui/impl/rest/panels/request/views/json/JsonResponseView.java):
  - Populated the response toolbar with **Pretty / Raw** toggle buttons, **Collapse All**, **Expand All**, **Wrap**, and **Copy**.
  - Updated JSON formatting to use Jackson `JsonUtil` directly and immediately reparse code folds (`editor.getFoldManager().reparse()`).
- [`soapui/src/main/java/com/eviware/soapui/support/xml/SyntaxEditorUtil.java`](soapui/src/main/java/com/eviware/soapui/support/xml/SyntaxEditorUtil.java):
  - Fixed `createDefaultJsonSyntaxTextArea()` to use `SyntaxConstants.SYNTAX_STYLE_JAVASCRIPT` instead of `SYNTAX_STYLE_XML`.
  - Added recursive `setAllFoldsCollapsed(RSyntaxTextArea, boolean)` helper.
  - Updated `decorateSyntaxArea(RSyntaxTextArea)` to delegate styling to `ModernTheme.styleCodeEditor`.

### 5. Endpoint Explorer Dark Theme
- [`soapui/src/main/java/com/eviware/soapui/impl/rest/actions/explorer/EndpointExplorerAction.java`](soapui/src/main/java/com/eviware/soapui/impl/rest/actions/explorer/EndpointExplorerAction.java): Appends `?theme=dark` or `?theme=light` to the starter page URL based on `ModernTheme.isDark()`.
- [`soapui/src/main/resources/com/eviware/soapui/explorer/soapui-pro-api-endpoint-explorer-starter-page.html`](soapui/src/main/resources/com/eviware/soapui/explorer/soapui-pro-api-endpoint-explorer-starter-page.html): Applies `html.dark-theme` styling for inputs, jQuery UI tabs/selectmenu, raw response container, Send/Save/Close buttons, inverted `.ui-icon` sprites, and WebKit scrollbars.

### 6. Global Theme & Swing Component Cleanup
Removed hardcoded `Color.WHITE` fills, backgrounds, borders, and legacy UI delegates so theme colors flow from FlatLaf / `UIManager`:

- **Core Swing Utilities & Containers**:
  - [`UISupport.java`](soapui/src/main/java/com/eviware/soapui/support/UISupport.java), [`JXToolBar.java`](soapui/src/main/java/com/eviware/soapui/support/components/JXToolBar.java), [`JInspectorPanelImpl.java`](soapui/src/main/java/com/eviware/soapui/support/components/JInspectorPanelImpl.java), [`Editor.java`](soapui/src/main/java/com/eviware/soapui/support/editor/Editor.java), [`XmlSourceEditorView.java`](soapui/src/main/java/com/eviware/soapui/support/editor/views/xml/source/XmlSourceEditorView.java), [`JTableFactory.java`](soapui/src/main/java/com/eviware/soapui/support/swing/JTableFactory.java)
- **Editors, Status Bars, Metrics & Property Tables**:
  - [`ParametersField.java`](soapui/src/main/java/com/eviware/soapui/impl/rest/panels/request/ParametersField.java), [`JPropertiesTable.java`](soapui/src/main/java/com/eviware/soapui/support/components/JPropertiesTable.java), [`JDebugPropertiesTable.java`](soapui/src/main/java/com/eviware/soapui/support/components/JDebugPropertiesTable.java), [`JEditorStatusBar.java`](soapui/src/main/java/com/eviware/soapui/support/components/JEditorStatusBar.java), [`JEditorStatusBarWithProgress.java`](soapui/src/main/java/com/eviware/soapui/support/components/JEditorStatusBarWithProgress.java), [`MetricsPanel.java`](soapui/src/main/java/com/eviware/soapui/support/components/MetricsPanel.java), [`PropertyExpansionPopupListener.java`](soapui/src/main/java/com/eviware/soapui/support/propertyexpansion/PropertyExpansionPopupListener.java), [`OAuth2ScriptsEditor.java`](soapui/src/main/java/com/eviware/soapui/support/editor/inspectors/auth/OAuth2ScriptsEditor.java)
- **WSDL, Project, TestCase, Assertion & Tool Panels**:
  - [`JProjectTestSuiteList.java`](soapui/src/main/java/com/eviware/soapui/impl/wsdl/panels/project/JProjectTestSuiteList.java), [`JTestSuiteTestCaseList.java`](soapui/src/main/java/com/eviware/soapui/impl/wsdl/panels/testsuite/JTestSuiteTestCaseList.java), [`TestOnDemandPanel.java`](soapui/src/main/java/com/eviware/soapui/impl/wsdl/panels/testcase/TestOnDemandPanel.java), [`AddAssertionPanel.java`](soapui/src/main/java/com/eviware/soapui/impl/wsdl/panels/assertions/AddAssertionPanel.java), [`WsdlInterfaceDesktopPanel.java`](soapui/src/main/java/com/eviware/soapui/impl/wsdl/panels/iface/WsdlInterfaceDesktopPanel.java), [`DefaultEndpointStrategyConfigurationPanel.java`](soapui/src/main/java/com/eviware/soapui/impl/wsdl/endpoint/DefaultEndpointStrategyConfigurationPanel.java), [`ProcessDialog.java`](soapui/src/main/java/com/eviware/soapui/impl/wsdl/actions/iface/tools/support/ProcessDialog.java), [`ShowConfigFileAction.java`](soapui/src/main/java/com/eviware/soapui/impl/wsdl/actions/iface/tools/support/ShowConfigFileAction.java), [`SumbitUserInfoAction.java`](soapui/src/main/java/com/eviware/soapui/actions/SumbitUserInfoAction.java)
- **WS-Security, Load Test Statistics & Security Scan Panels**:
  - [`SAMLAttributeValuesTable.java`](soapui/src/main/java/com/eviware/soapui/impl/wsdl/support/wss/support/SAMLAttributeValuesTable.java), [`WSPartsTable.java`](soapui/src/main/java/com/eviware/soapui/impl/wsdl/support/wss/support/WSPartsTable.java), [`JStatisticsGraph.java`](soapui/src/main/java/com/eviware/soapui/impl/wsdl/panels/loadtest/JStatisticsGraph.java), [`JStatisticsHistoryGraph.java`](soapui/src/main/java/com/eviware/soapui/impl/wsdl/panels/loadtest/JStatisticsHistoryGraph.java), [`StatisticsDesktopPanel.java`](soapui/src/main/java/com/eviware/soapui/impl/wsdl/panels/loadtest/StatisticsDesktopPanel.java), [`StatisticsHistoryDesktopPanel.java`](soapui/src/main/java/com/eviware/soapui/impl/wsdl/panels/loadtest/StatisticsHistoryDesktopPanel.java), [`SecurityTestDesktopPanel.java`](soapui/src/main/java/com/eviware/soapui/security/panels/SecurityTestDesktopPanel.java), [`ProgressBarSecurityScanAdapter.java`](soapui/src/main/java/com/eviware/soapui/security/support/ProgressBarSecurityScanAdapter.java), [`ProgressBarSecurityTestAdapter.java`](soapui/src/main/java/com/eviware/soapui/security/support/ProgressBarSecurityTestAdapter.java), [`ProgressBarSecurityTestStepAdapter.java`](soapui/src/main/java/com/eviware/soapui/security/support/ProgressBarSecurityTestStepAdapter.java)

---

## Build, Run & Verification

### Maven Commands (Windows)
- Compile and run REST UI/request tests offline (once dependencies are cached):
  ```powershell
  mvn test -pl soapui "-Dtest=RestRequestDesktopPanelTest,RestTestRequestDesktopPanelTest,RestRequestTest" -o
  ```
- If Maven needs online resolution behind a Windows corporate certificate store:
  ```powershell
  mvn test -pl soapui "-Djavax.net.ssl.trustStoreType=Windows-ROOT"
  ```
- Verified test result: **38 tests run, 0 failures, 0 errors** (2 pre-existing skipped).

### Running from IntelliJ IDEA
Because SoapUI uses `xmlbeans-maven-plugin` (`generate-sources` -> `target/generated-classes/xmlbeans`), either delegate IntelliJ's build/run actions to Maven or ensure `soapui/target/generated-classes/xmlbeans` is present on the module classpath after running `mvn compile`.
