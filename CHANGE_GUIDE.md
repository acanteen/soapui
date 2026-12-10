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
- Added `com.formdev:flatlaf-fonts-jetbrains-mono` (`<flatlaf-fonts-jetbrains-mono.version>2.304</flatlaf-fonts-jetbrains-mono.version>`), which bundles the JetBrains Mono editor font (SIL Open Font License). The launchers and installer pick it up from `lib/` like every other dependency.

### 2. Theme System, Shell & Startup Behavior
- [`soapui/src/main/java/com/eviware/soapui/support/ui/ModernTheme.java`](soapui/src/main/java/com/eviware/soapui/support/ui/ModernTheme.java) *(new)*:
  - Defines `ThemeMode.DARK` (`"Dark"`) and `ThemeMode.LIGHT` (`"Light"`), persisted under `soapui.modern.theme.v3`.
  - Configures `FlatMacDarkLaf` / `FlatMacLightLaf` on macOS and `FlatDarkLaf` / `FlatLightLaf` on Windows and Linux, plus shared design tokens (rounded 8px control arcs, pill scrollbars/progress bars, JetBrains Blue focus accent `#3574F0`, underlined 30px tabs, 5px splitters). See section 8 for fonts.
  - Provides `styleCodeEditor(RSyntaxTextArea)`, `styleCodeScrollPane(RTextScrollPane)`, `refreshOpenEditors(Component)`, and `getMethodColor(String)`.
- [`soapui/src/main/java/com/eviware/soapui/SoapUI.java`](soapui/src/main/java/com/eviware/soapui/SoapUI.java):
  - Calls `ModernTheme.init()` in `main()` and removes `setBackgroundsToWhite()` and `UIManager.put("ToggleButton.select", Color.WHITE)`.
  - Adds **View > Theme** (`buildViewMenu()`) for live Dark/Light switching.
  - Cleans up the main menu bar and toolbar (replaced `RoundButton` on **Endpoint Explorer** with a `ModernTheme.ACCENT_BLUE` `JButton`; the forum search box was later replaced by a memory indicator, see section 8).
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

### 7. Large Payload Performance & Thread Safety
Large SOAP/XML messages (tested with 8–34 MB request bodies, 8 tabs open, 8 requests sent at once) froze the UI for up to ~2 s per response, and every send threw `IllegalStateException` once FlatLaf was introduced.

- **Submit callbacks on the EDT** — [`AbstractHttpRequestDesktopPanel.java`](soapui/src/main/java/com/eviware/soapui/impl/support/panels/AbstractHttpRequestDesktopPanel.java): the panel now registers an `EdtSubmitListener` adapter. `beforeSubmit` / `afterSubmit` previously ran on the submit worker thread and touched Swing components (FlatLaf's `FlatProgressBarUI` throws `IllegalStateException` for off-EDT `setIndeterminate`, which aborted `afterSubmit` before the status message, auto-validation and submit cleanup). The model is still updated on the worker, in submit order (`request.setResponse`, after pretty-printing the response there); only the panel update moves to the EDT, so a looping test case can't have a newer response replaced by an older one. `beforeSubmit` waits for the EDT for at most 10 s, then proceeds, so a UI thread that is itself waiting on the submit cannot deadlock. The SOAP/REST/HTTP/GraphQL test-step panels register the same adapter. Focus is no longer pulled to the response editor of a tab that isn't showing.
- **Editor document updates on the EDT** — [`AbstractXmlEditorView.java`](soapui/src/main/java/com/eviware/soapui/support/editor/views/AbstractXmlEditorView.java): document changes fired from submit/test-runner threads read (and so pretty-print) the content on that thread, then update the editor on the EDT, coalescing bursts. [`JsonResponseView.java`](soapui/src/main/java/com/eviware/soapui/impl/rest/panels/request/views/json/JsonResponseView.java) likewise formats the JSON on the delivering thread and sets the text on the EDT. (The large-document folding rule below applies to the XML editor only; the JSON view still re-parses folds after each response.)
- **Highlighting kept, whole-document measuring removed** — new [`LargeDocumentSyntaxTextArea`](soapui/src/main/java/org/fife/ui/rsyntaxtextarea/LargeDocumentSyntaxTextArea.java) / [`LargeDocumentSyntaxView`](soapui/src/main/java/org/fife/ui/rsyntaxtextarea/LargeDocumentSyntaxView.java) (in RSyntaxTextArea's package because the hooks are package-private): for documents ≥ 500,000 characters, line widths for the horizontal scrollbar are computed from character counts instead of running the XML highlighter over every line. Used by `XmlSourceEditorView` and `SyntaxEditorUtil`.
- **Hidden tabs update lazily** — [`XmlSourceEditorView.java`](soapui/src/main/java/com/eviware/soapui/support/editor/views/xml/source/XmlSourceEditorView.java): a large content change for an editor that isn't showing is applied when it is shown (or when its text is read, validated or a location is set).
- **Code folding off by default for large documents** — same file: above the threshold a bar reads *"Large document (N MB): code folding is off to keep the editor responsive"* with a **Turn on folding** button. Syntax highlighting stays on.
- **Heap limit** — GUI launchers [`soapui.sh`](soapui-installer/src/dist/bin/soapui.sh) / [`soapui.bat`](soapui-installer/src/dist/bin/soapui.bat) (and `dist_standalone`) use `-XX:MaxRAMPercentage=50` instead of `-Xmx1024m`; the install4j memory calculation is capped at 4096 MB instead of 1000 MB. Command-line runners are unchanged.

Measured on the 286 MB `Malibu-RPQ-Suite` project: the 8 largest requests (8–34 MB) open as tabs, 8 sends per round against a local echo server, 3 rounds. Each round also checks that every response editor shows exactly its response (8/8 every round):

| | Before | After |
|---|---|---|
| Open 8 tabs | 6.3 s | 3.5 s |
| Longest UI freeze per round of sends | 1.2–1.9 s | 0.11–0.18 s |
| Total UI freeze per round of sends | 3.7–5.7 s | 0.2–0.5 s |
| `IllegalStateException` per send | 1 | 0 |
| First view of a tab with a new 8–34 MB response | (paid when it arrived) | about 0.5–0.7 s |
| Typing in the 34 MB request | — | keystrokes up to ~220 ms, mostly GC from copying the full text per keystroke (not yet addressed) |

A large SOAP test step run four times back to back (with the UI thread kept busy) ends with the model and the open step editor on the last response.

### 8. Native Look, Fonts, Toolbar & Incremental Find
- **Platform themes** — [`ModernTheme.java`](soapui/src/main/java/com/eviware/soapui/support/ui/ModernTheme.java): macOS uses FlatLaf's macOS Dark/Light themes; Windows and Linux use FlatLaf Dark/Light (FlatLaf draws the Windows 10/11 title bar with the menu bar embedded). The saved Dark/Light choice is unchanged. On macOS the main window's title bar takes the theme's background (`apple.awt.transparentTitleBar`) and its title text is hidden, because macOS would draw it in the system appearance's colour. The macOS system properties (`apple.laf.useScreenMenuBar`, application name) are now set at the start of `main()`, before the look and feel is installed.
- **Fonts** — the interface no longer forces a font. The old code asked for Segoe UI / Inter / SF Pro Text and, on a Mac, ended up with the generic `SansSerif`; FlatLaf's platform default is now used (Helvetica Neue on macOS, Segoe UI on Windows). Code and payload editors default to the bundled **JetBrains Mono 13** instead of Courier 11 (`UISupport.getEditorFont()`), so they look the same on every platform. A font chosen in **Preferences > Editor Settings** still wins and is now also applied on theme switches (`styleCodeEditor` used to override it). A stored value equal to the old default (`Courier 11`) is treated as "not chosen".
- **Toolbar** — the "Search forum..." box and its button are gone (the **Forum** button stays). In their place, [`MemoryIndicator`](soapui/src/main/java/com/eviware/soapui/support/components/MemoryIndicator.java) shows Java heap use (e.g. *Memory 1.2 GB / 6.0 GB*), turns orange above 75% and red above 90%, and opens the **memory log** when clicked.
- **Error count on the log tabs** — [`LogBadge`](soapui/src/main/java/com/eviware/soapui/support/log/LogBadge.java) puts a red count on the **error log** tab for errors logged while that log isn't open, so they're noticed with the log panel collapsed. It clears when the log is opened. (The log panel already starts collapsed unless **Show Log Tabs** is on in Preferences.)
- **Incremental find** — new [`IncrementalFindBar`](soapui/src/main/java/com/eviware/soapui/support/components/IncrementalFindBar.java) and [`TextSearch`](soapui/src/main/java/com/eviware/soapui/support/components/TextSearch.java) replace the three modal Find/Replace dialogs (`XmlSourceEditorView`'s inner dialog, `ui.support.FindAndReplaceDialogView`, `support.actions.FindAndReplaceDialog` for text components) in the SOAP/XML, JSON, Groovy and plain-text editors:
  - **⌘F / Ctrl+F** opens a bar over the top-right of the editor. Each keystroke searches, highlights every match on screen, jumps to the nearest match at or after the cursor, and shows *3 of 17* (or *No results* with a warning outline).
  - **Enter / Shift+Enter** go to the next / previous match, wrapping around; also **F3 / Shift+F3**, and **⌘G / Shift+⌘G** on macOS (Ctrl+G stays *Go To Line*). **Esc** closes the bar and leaves the current match selected.
  - Options: **Aa** match case, **W** whole words, **.\*** regular expression (an invalid pattern shows an error outline and tooltip).
  - The **›** toggle shows a Replace row with **Replace** and **Replace All** (one undo step in syntax editors). It isn't offered in read-only editors such as responses. Find now also works in the read-only editors created by `SyntaxEditorUtil`.
  - Large payloads: the search runs on a background thread over one copy of the text, made once per document change; typing waits 150 ms for a pause in documents over 200,000 characters; only matches in the visible part of the editor are highlighted (at most 2,000), and at most 1,000,000 matches are collected. The old dialog's *Selected Lines* scope and *Backward* direction were dropped (Shift+Enter searches backwards).

Measured on the 34 MB request in `Malibu-RPQ-Suite`, typing a query one character every 60 ms:

| Query | Matches | Longest UI pause while typing | Result shown after last key |
|---|---|---|---|
| `soapenv:Envelope` | 2 | 9 ms | ~0.2–0.4 s |
| `SOAPENV:ENVELOPE` (case-insensitive) | 2 | 6 ms | ~0.2 s |
| `<` | 563,317 | 4 ms | ~0.2 s |

Next / previous match: under 5 ms. Tests: [`TextSearchTest`](soapui/src/test/java/com/eviware/soapui/support/components/TextSearchTest.java), [`IncrementalFindBarTest`](soapui/src/test/java/com/eviware/soapui/support/components/IncrementalFindBarTest.java).

### 9. Large REST/JSON payloads
Measured with a generated REST project: 8 requests of 1–30 MB of JSON sent to a local REST mock that returns 0.5–12 MB, with a 4 GB heap.

- **Deadlock fixed.** Responses arrive on background threads, and the response editor used to switch its tab (Raw/JSON/XML) from that thread. That could deadlock against the UI thread while it was loading a large response. `Editor` and `ResponseMessageXmlEditor` now handle document changes on the UI thread.
- **No eager JSON→XML conversion.**
  - REST, HTTP and GraphQL test steps used to convert every response to XML (json-lib) just to send a property-change event. That costs seconds per multi-MB response.
  - The event is now sent without the value, and `ResponseAsXml` is built (and cached) only when something reads it.
  - Response editors only prepare their XML when their view is active, and the read-only XML view skips JSON responses.
- **Faster JSON formatting.** Auto-format and *Format* use Jackson (`JsonUtil.parseJsonDocument`) instead of json-lib validation. Large requests that are already formatted are left alone.
- **Lighter editors for large documents** (500,000 characters or more), via `SyntaxEditorUtil.applyLargeDocumentSettings`:
  - Code folding and bracket matching are off; *Collapse All* / *Expand All* turn folding back on.
  - Syntax highlighting stays on.
  - The JSON response view uses `LargeDocumentSyntaxTextArea`.
  - Read-only response editors discard their undo history, which was keeping every earlier response in memory.

| Measurement | Before | After |
|---|---|---|
| Open 8 request tabs | 11 s (15 MB tab alone 19.5 s) | 2.8 s |
| Send all 8 requests (one round) | 39–107 s, freezes up to 37 s | 2.4–2.9 s, longest freeze 0.4–0.7 s |
| Memory still in use after 3 rounds | 1.9 → 2.2 → 2.7 GB, growing | 1.8 → 1.9 → 1.9 GB, flat |
| Test case "Bulk payloads (1–30 MB)" | 72 s (34 s once sends were fixed) | 4.7 s |
| Test case "Mixed load" (16 steps) | 6.5 s | 1.6 s |
| Find in the 30 MB request | under 25 ms per keystroke | unchanged |

### 10. One toolbar for every code editor
Every code editor now has the same toolbar: the XML and JSON views of requests and responses, the REST/HTTP request body, and the SOAP and mock editors. The toolbar is [`CodeEditorToolbar`](soapui/src/main/java/com/eviware/soapui/support/components/CodeEditorToolbar.java).

| Control | Editable editors (request bodies, SOAP requests) | Read-only editors (responses) |
|---|---|---|
| **Beautify** (⇧⌘F / Alt+F) | Pretty-prints the JSON or XML | Pretty-prints what is shown; the stored response is unchanged |
| **Auto-Format** | Pretty-prints JSON/XML pasted into an empty or fully selected editor (REST bodies: JSON also on load) | Shows unformatted responses pretty-printed (JSON: on = old *Pretty*, off = old *Raw*) |
| **Collapse All / Expand All** | Folds all blocks; turns folding on for large documents | same |
| **Wrap** | Wraps long lines; off and disabled at 500,000+ characters | same |
| **Copy** | Copies the whole content | same |

- Wrap is disabled for large documents because it froze the 30 MB body: about 5 s to turn on, then up to 11 s per scroll.
- **Auto-Format now reacts only to pastes that replace the whole document.** Before, any insert of more than one character counted, so pressing Enter (auto-indent) in a valid JSON body reformatted it and moved the cursor to the top. `LargeDocumentSyntaxTextArea` now reports such pastes and drops through `addDocumentPastedListener`.
- Pasting a single value never reformats the document. Reformatting the whole SOAP envelope would also have dropped the `<?xml?>` declaration and turned CDATA sections into escaped text.
- The Beautify shortcut (⇧⌘F / Alt+F) runs the same formatting in every editor. Toggling Auto-Format on a response shows it again, either formatted or as it was received.
- Read-only XML views no longer write their displayed text back into the document. Formatting a response with ⇧⌘F used to overwrite the stored XML.
- Tests: `CodeEditorToolbarTest`, `XmlSourceEditorViewToolbarTest`.

### 11. Light and dark mode everywhere
Every screen and dialog now follows the theme, including after switching between light and dark while the app is open (**View > Theme**). Before, many panels kept hard-coded light colours. For example, ⌘W (*Switch Window*) and every dialog header showed light text on a white-to-grey fade in dark mode.

**Rule for new code: do not hard-code a colour.** Leave it to the look and feel. If a colour is really needed, use the helpers in [`ModernTheme`](soapui/src/main/java/com/eviware/soapui/support/ui/ModernTheme.java):

| Need | Use |
|---|---|
| Lines, outlines, grid lines | `ModernTheme.createSeparatorBorder(top, left, bottom, right)` (painted in the current border colour) |
| Link, hint/placeholder, success, failure, warning, info text | `getLinkColor()`, `getHintColor()`, `getSuccessColor()`, `getFailureColor()`, `getWarningColor()`, `getInfoColor()`: at least 4.5:1 contrast in both themes |
| Status backgrounds, grouped cards, highlights | `getSuccessBackground()`, `getFailureBackground()`, `getCardBackground()`, `getHighlightBackground()` |
| A colour kept in a field or a static (renderers, graphs, forms) | `ModernTheme.adaptive(light, dark)` or `ModernTheme.adaptive(ModernTheme::getLinkColor)`: one object that paints the light or dark value, whichever theme is active |
| Code editors | `ModernTheme.styleCodeEditor` / `styleCodeScrollPane` (the Groovy script editor was white in dark mode) |

What changed:
- **Dialog headers** ([`DescriptionPanel`](soapui/src/main/java/com/eviware/soapui/support/DescriptionPanel.java)) and **tab strips** (`GradientPanel`) are flat. The fade from hard-coded white is gone.
- **Progress bars:**
  - They no longer sit in a light-grey Aqua frame on macOS.
  - The pass/fail colours are now theme-aware: test case, test suite, project and security test.
- **Fixed in specific panels:**
  - Security test step list: a light-grey list with near-white text in dark mode; after a theme switch it also lost its full-width rows.
  - Add Assertion: in light mode the selected category was white on white. On macOS, row striping painted over the selection in every striped table (property, parameter and assertion tables).
  - Auth forms: light-grey card backgrounds; the OAuth success and failure fields.
  - Log level colours.
  - Load-test graph lines: TPS was black on black.
  - Interface overview: links and table header.
  - Resolve dialog.
  - Form field borders.
  - The first-run "Stay Tuned" dialog.
  - Memory indicator and empty-desktop hint: too faint in light mode.
- **Icons:** 26 legacy icons with an opaque white square background (including the "?" help icon) now have transparent backgrounds.
- **Theme switch:** it now restyles code editors in every window, not only the main window.
- **Dark glyphs in legacy icons:** in dark mode, icons loaded through `UISupport.createImageIcon` paint a lifted variant ([`ThemedImageIcon`](soapui/src/main/java/com/eviware/soapui/support/ThemedImageIcon.java)).
  - Pixels darker than about 18% luminance are lightened, keeping hue and saturation: black becomes light grey, and navy becomes light blue. Brighter colours are left alone.
  - Icons with a dark glyph on their own bright chip (plus, minus, the green "valid" badges) and brand artwork (SoapUI and trial logos) are not changed.
  - The variant is made once, on first paint in dark mode. The theme is checked on every paint.
- **SwaggerHub import dialog (JavaFX):** it gets a dark stylesheet, `css/swaggerhub-plugin-dark.css`, when the app is dark. It is applied to the dialog and to its alerts.
- **Memory monitor graph:** it now follows the theme (editor background, border-coloured grid, success-green used bar) and uses the UI font instead of Times New Roman.
- **Default (OK) buttons:** the accent blue is deeper (#2563EB, about 5.2:1 with white text, up from 3:1). The hover and pressed shades are set explicitly.
- **Not covered:** web pages shown in the embedded browser keep their own styling.
- **Tests:** `ModernThemeColorsTest`, `ThemedImageIconTest`.
- **Checking it:** a render-and-measure check opened 23 surfaces in dark mode, light mode and after switching both ways, and flagged light patches in dark mode and text below 3:1 contrast. The surfaces were:
  - Main window and first-run dialog
  - SOAP, REST and test-step editors
  - Auth inspector (OAuth 2 and Basic)
  - Interface, service and resource overviews
  - Project, test suite, test case, load test, security test and mock service panels
  - Groovy and Property Transfer steps
  - Navigator and logs
  - Switch Window, Add Assertion and Preferences dialogs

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

### Windows installer
The installer bundles a Java runtime and is built with NSIS (`makensis`), so it can be built on macOS or Linux too. The repo's install4j profile needs a commercial install4j licence; this route doesn't.
```sh
mvn install -pl soapui -am -DskipTests                 # put the current jar in ~/.m2, which the assembly uses
mvn package -pl soapui-installer -Passembly -DskipTests
soapui-installer/src/nsis/build-windows-installer.sh 5.10.2-beta.1 \
    soapui-installer/target/assemblies/SoapUI-5.10.2-SNAPSHOT-windows-bin.zip <Windows x64 JRE 17+ zip>
```
- **Output:** `soapui-installer/target/windows-installer/`, containing a setup `.exe`, a portable zip and `SHA256SUMS.txt`.
- **Install:** the installer is per user (no administrator rights) and goes to `%LOCALAPPDATA%\Programs`.
- **Launch:**
  - Shortcuts start `bin\SoapUI.vbs`, which runs `soapui.bat` without a console window.
  - The `.bat` launchers use the bundled `jre` folder when it exists.

### Running from IntelliJ IDEA
Because SoapUI uses `xmlbeans-maven-plugin` (`generate-sources` -> `target/generated-classes/xmlbeans`), either delegate IntelliJ's build/run actions to Maven or ensure `soapui/target/generated-classes/xmlbeans` is present on the module classpath after running `mvn compile`.
