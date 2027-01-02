package com.bwxor.piejfx.controller.impl;

import com.bwxor.piejfx.controller.MaximizableViewController;
import com.bwxor.piejfx.factory.ContextMenuFactory;
import com.bwxor.piejfx.factory.FindReplaceHBoxFactory;
import com.bwxor.piejfx.service.SearchInFilesDialogService;
import com.bwxor.piejfx.state.*;
import com.bwxor.piejfx.type.ReloadConvertOption;
import com.bwxor.plugin.dto.TabState;
import com.bwxor.plugin.type.RemoveSelectedTabFromPaneOption;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import org.fxmisc.richtext.CodeArea;

import java.io.File;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class EditorViewController extends MaximizableViewController {
    private List<String> parameters;
    private boolean themesMenuLoaded = false;
    @FXML
    private Label titleBarLabel;
    @FXML
    private SplitPane verticalSplitPane;
    @FXML
    private SplitPane horizontalSplitPane;
    @FXML
    private TabPane editorTabPane;
    @FXML
    private TabPane splitTabPane;
    @FXML
    private TreeView folderTreeView;
    @FXML
    private TabPane terminalTabPane;
    @FXML
    private Menu themesMenu;
    @FXML
    private MenuBar menuBar;
    @FXML
    private MenuItem charsetMenuItem;
    @FXML
    private Label lineColLabel;
    @FXML
    private Label numCharsLabel;
    @FXML
    private MenuButton encodingMenuButton;
    @FXML
    private HBox statusBar;
    @FXML
    private Label wordWrapLabel;

    public void setParameters(List<String> parameters) {
        this.parameters = parameters;
    }

    public void handleParameters() {
        ServiceState serviceState = ServiceState.instance;
        UIState uiState = UIState.instance;

        if (!parameters.isEmpty()) {
            ServiceState.instance.getFileService().openFile(new File(parameters.getFirst()));
        } else {
            ServiceState.instance.getEditorTabPaneService().addTabToPane("Untitled");
        }

        titleBarLabel.setText(editorTabPane.getSelectionModel().getSelectedItem().getText());

        verticalSplitPane.getItems().remove(terminalTabPane);
        horizontalSplitPane.getItems().remove(splitTabPane);
        editorTabPane.setContextMenu(ContextMenuFactory.createEditorTabPaneContextMenu());
        terminalTabPane.setContextMenu(ContextMenuFactory.createTerminalTabPaneContextMenu());

        editorTabPane.getSelectionModel().selectedItemProperty().addListener(
                (_, _, newTab) -> {
                    if (newTab != null) {
                        var codeArea = (CodeArea) ((VBox) editorTabPane.getSelectionModel().getSelectedItem().getContent()).getChildren().getLast();

                        if (CodeAreaState.instance.getIndividualStates().get(editorTabPane.getSelectionModel().getSelectedIndex()).isSaved()) {
                            titleBarLabel.setText(newTab.getText());
                        } else {
                            titleBarLabel.setText(newTab.getText().substring(1));
                        }
                        uiState.getLineColLabel().setText((codeArea.getCurrentParagraph() + 1) + ":" + (codeArea.getCaretColumn() + 1));
                        uiState.getNumCharsLabel().setText(codeArea.getText().length() + " chars");

                        // Update encoding button to show current tab's encoding
                        updateEncodingButtonText();

                        var codeAreaState = CodeAreaState.instance.getIndividualStates().get(editorTabPane.getSelectionModel().getSelectedIndex());
                        serviceState.getPluginService().invokeOnTabChange(new TabState(newTab.getText(), codeAreaState.getOpenedFile()));
                    }
                }
        );

        folderTreeView.setContextMenu(ContextMenuFactory.createFolderTreeViewContextMenu(folderTreeView));
        folderTreeView.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);

        folderTreeView.setOnKeyPressed(e -> {
            if (e.isControlDown()) {
                if (e.getCode().equals(KeyCode.C)) {
                    serviceState.getFolderTreeViewService().copyFiles(folderTreeView);
                } else if (e.getCode().equals(KeyCode.V)) {
                    serviceState.getFolderTreeViewService().pasteFiles(folderTreeView);
                }
            } else {
                if (e.getCode().equals(KeyCode.DELETE)) {
                    serviceState.getFolderTreeViewService().deleteFiles(folderTreeView);
                } else if (e.getCode().equals(KeyCode.ENTER)) {
                    serviceState.getFolderTreeViewService().openFiles(folderTreeView);
                }
            }
        });
    }

    /**
     * Loads plugins in the background, then runs their onLoad hooks on the FX thread.
     * Called after the window has been shown so it stays off the startup path.
     */
    public void loadPlugins() {
        CompletableFuture.runAsync(() ->
                LoadedPluginsState.instance.setPlugins(ServiceState.instance.getPluginService().getPlugins())
        ).thenRun(() ->
                Platform.runLater(() -> ServiceState.instance.getPluginService().invokeOnLoad())
        );
    }

    @FXML
    public void initialize() {
        UIState uiState = UIState.instance;

        uiState.setHorizontalSplitPane(horizontalSplitPane);
        uiState.setVerticalSplitPane(verticalSplitPane);
        uiState.setSplitTabPane(splitTabPane);
        uiState.setFolderTreeView(folderTreeView);
        uiState.setEditorTabPane(editorTabPane);
        uiState.setTerminalTabPane(terminalTabPane);
        uiState.setTitleBarLabel(titleBarLabel);
        uiState.setThemesMenu(themesMenu);
        uiState.setMenuBar(menuBar);
        uiState.setLineColLabel(lineColLabel);
        uiState.setNumCharsLabel(numCharsLabel);
        uiState.setStatusBar(statusBar);

        // Apply status bar visibility from config
        boolean statusBarVisible = StatusBarState.instance.isStatusBarVisible();
        statusBar.setVisible(statusBarVisible);
        statusBar.setManaged(statusBarVisible);

        // Initialize word wrap label state
        updateWordWrapLabelText();

        // JavaFX won't open an empty menu, so keep a disabled placeholder until the real items are built
        MenuItem loadingItem = new MenuItem("Loading themes...");
        loadingItem.setDisable(true);
        themesMenu.getItems().add(loadingItem);

        // Theme items are built the first time the Themes menu opens, not at startup
        themesMenu.setOnShowing(_ -> {
            if (!themesMenuLoaded) {
                themesMenuLoaded = true;
                themesMenu.getItems().remove(loadingItem);
                ServiceState.instance.getThemeService().loadMenuWithThemes(ThemeState.instance.getThemes());
            }
        });
    }

    public void focusCodeArea() {
        Tab selectedTab = editorTabPane.getSelectionModel().getSelectedItem();
        if (selectedTab != null && selectedTab.getContent() instanceof VBox vBox && vBox.getChildren().getLast() instanceof CodeArea codeArea) {
            codeArea.requestFocus();
        }
    }

    @FXML
    public void onCloseButtonClick() {
        int size = editorTabPane.getTabs().size();
        editorTabPane.getSelectionModel().select(size - 1);

        for (int i = 0; i < size; i++) {
            var saveResponse = ServiceState.instance.getEditorTabPaneService().removeSelectedTabFromPane();
            if (saveResponse.equals(RemoveSelectedTabFromPaneOption.CANCELLED)) {
                return;
            }
        }

        Stage stage = (Stage) closeButton.getScene().getWindow();
        stage.close();
        ServiceState.instance.getStartStopService().close();
    }

    @FXML
    public void onNewButtonClickEvent() {
        ServiceState.instance.getEditorTabPaneService().addTabToPane("Untitled");
    }

    @FXML
    public void onOpenButtonClickEvent() {
        ServiceState.instance.getFileService().openFile();
    }

    @FXML
    public void onOpenFolderButtonClickEvent() {
        ServiceState.instance.getFileService().openFolder();
    }

    @FXML
    public void onSaveButtonClickEvent() {
        ServiceState.instance.getFileService().saveFile();
    }

    @FXML
    public void onSaveAsButtonClickEvent() {
        ServiceState.instance.getFileService().saveFileAs();
    }

    @FXML
    public void onManagePluginsButtonClickEvent() {
        ServiceState.instance.getGetPluginsViewService().showManagePluginsView();
    }

    @FXML
    public void onAboutButtonClickEvent() {
        ServiceState.instance.getViewService().displayView("about-view.fxml");
    }

    @FXML
    public void onCheatsheetButtonClickEvent() {
        ServiceState.instance.getViewService().displayView("cheatsheet-view.fxml");
    }

    @FXML
    public void onWordWrapToggle(MouseEvent event) {
        boolean newWordWrapState = !WordWrapState.instance.isWordWrapEnabled();
        WordWrapState.instance.setWordWrapEnabled(newWordWrapState);

        // Apply word wrap to all open code areas
        TabPane editorTabPane = UIState.instance.getEditorTabPane();
        if (editorTabPane != null) {
            for (Tab tab : editorTabPane.getTabs()) {
                VBox vBox = (VBox) tab.getContent();
                CodeArea codeArea = (CodeArea) vBox.getChildren().getLast();
                codeArea.setWrapText(newWordWrapState);
            }
        }

        // Save the configuration
        ServiceState.instance.getConfigurationService().rewriteConfig();

        // Update the label text
        updateWordWrapLabelText();
    }

    private void updateWordWrapLabelText() {
        wordWrapLabel.setText(WordWrapState.instance.isWordWrapEnabled() ? "Wrap: ON" : "Wrap: OFF");
    }

    @FXML
    public void onKeyPressed(KeyEvent keyEvent) {
        UIState uiState = UIState.instance;

        ServiceState.instance.getPluginService().invokeOnKeyPress(keyEvent);

        if (keyEvent.isControlDown() && keyEvent.isShiftDown()) { // Ctrl+Shift modifiers
            if (keyEvent.getCode().equals(KeyCode.N)) {
                ServiceState.instance.getFileService().showFileSearchWindow();
            } else if (keyEvent.getCode().equals(KeyCode.F)) {
                // Ctrl+Shift+F - Search in files
                // Check if a folder is opened
                if (FolderTreeViewState.instance.getOpenedFolder() == null) {
                    ServiceState.instance.getNotificationService().showNotificationOk("No folder is currently opened.");
                    return;
                }

                SearchInFilesDialogService searchService = SearchInFilesDialogService.getInstance();
                File openedFolder = FolderTreeViewState.instance.getOpenedFolder();
                searchService.setWorkspaceRoot(openedFolder);
                searchService.showSearchDialog((Stage) editorTabPane.getScene().getWindow());
            }
        } else if (keyEvent.isControlDown()) { // Ctrl modifier only
            if (keyEvent.getCode().equals(KeyCode.T)) {
                ServiceState.instance.getEditorTabPaneService().addTabToPane("Untitled");
            } else if (keyEvent.getCode().equals(KeyCode.W)) {
                ServiceState.instance.getEditorTabPaneService().removeSelectedTabFromPane();
            } else if (keyEvent.getCode().equals(KeyCode.S)) {
                ServiceState.instance.getFileService().saveFile();
            } else if (keyEvent.getCode().equals(KeyCode.B)) {
                ServiceState.instance.getTerminalTabPaneService().toggleTerminalTabPane();
            } else if (keyEvent.getCode().equals(KeyCode.G)) {
                if (FolderTreeViewState.instance.getOpenedFolder() != null) {
                    ServiceState.instance.getFolderTreeViewService().toggleFolderTreeView();
                } else {
                    ServiceState.instance.getFileService().openFolder();
                }
            } else if (keyEvent.getCode().equals(KeyCode.F)) {
                VBox vBox = (VBox) uiState.getEditorTabPane().getSelectionModel().getSelectedItem().getContent();

                var codeArea = (CodeArea) ((VBox) editorTabPane.getSelectionModel().getSelectedItem().getContent()).getChildren().getLast();

                if (vBox.getChildren().size() == 1) {
                    vBox.getChildren().add(0, FindReplaceHBoxFactory.createFindReplaceHBox(codeArea.getSelectedText()));
                    showFindPanelFocus(vBox, 0);
                } else {
                    hideFindPanel(vBox);
                }
            } else if (keyEvent.getCode().equals(KeyCode.R)) {
                VBox vBox = (VBox) uiState.getEditorTabPane().getSelectionModel().getSelectedItem().getContent();

                var codeArea = (CodeArea) ((VBox) editorTabPane.getSelectionModel().getSelectedItem().getContent()).getChildren().getLast();

                if (vBox.getChildren().size() == 1) {
                    vBox.getChildren().add(0, FindReplaceHBoxFactory.createFindReplaceHBox(codeArea.getSelectedText()));
                    showFindPanelFocus(vBox, 1);
                } else {
                    hideFindPanel(vBox);
                }
            }
        }
    }

    /**
     * Removes the find/replace panel and forces the tab to be laid out and repainted, then returns focus to the editor.
     */
    private void hideFindPanel(VBox vBox) {
        vBox.getChildren().removeFirst();
        vBox.requestLayout();
        Platform.runLater(() -> {
            vBox.applyCss();
            vBox.layout();
            if (vBox.getChildren().getLast() instanceof CodeArea codeArea) {
                codeArea.requestFocus();
            }
        });
    }

    /**
     * Forces the freshly added find/replace panel to be laid out and painted, then focuses one of its fields.
     */
    private void showFindPanelFocus(VBox vBox, int fieldIndex) {
        vBox.requestLayout();
        Platform.runLater(() -> {
            if (vBox.getChildren().getFirst() instanceof HBox panel) {
                vBox.applyCss();
                vBox.layout();
                panel.getChildren().get(fieldIndex).requestFocus();
            }
        });
    }

    /**
     * Updates the encoding button text to reflect the current tab's charset.
     */
    private void updateEncodingButtonText() {
        int selectedIndex = editorTabPane.getSelectionModel().getSelectedIndex();
        if (selectedIndex >= 0 && selectedIndex < CodeAreaState.instance.getIndividualStates().size()) {
            Charset charset = CodeAreaState.instance.getIndividualStates().get(selectedIndex).getCharset();
            encodingMenuButton.setText(charset.displayName());
        }
    }

    @FXML
    public void onEncodingSelected(ActionEvent actionEvent) {
        UIState uiState = UIState.instance;
        ServiceState serviceState = ServiceState.instance;

        MenuItem selectedItem = (MenuItem) actionEvent.getSource();
        String charsetName = selectedItem.getText();
        Charset selectedCharset = Charset.forName(charsetName);

        int selectedTabIndex = uiState.getEditorTabPane().getSelectionModel().getSelectedIndex();
        if (selectedTabIndex < 0) {
            return;
        }

        CodeAreaState.IndividualState codeAreaState = CodeAreaState.instance.getIndividualStates().get(selectedTabIndex);
        Tab selectedTab = uiState.getEditorTabPane().getSelectionModel().getSelectedItem();

        if (!(selectedTab.getContent() instanceof VBox vBox) || !(vBox.getChildren().getLast() instanceof CodeArea codeArea)) {
            return;
        }

        if (selectedCharset.equals(codeAreaState.getCharset())) {
            return;
        }

        // Untitled tabs have no file on disk: just remember the charset for future saves
        if (codeAreaState.getOpenedFile() == null) {
            codeAreaState.setCharset(selectedCharset);
            encodingMenuButton.setText(selectedCharset.displayName());
            return;
        }

        String message = "Reload the file in the editor as " + selectedCharset.displayName()
                + ", or convert the file by saving it as " + selectedCharset.displayName() + "?";
        if (!codeAreaState.isSaved()) {
            message += "\nReload discards your unsaved changes; convert saves them.";
        }

        ReloadConvertOption option = serviceState.getNotificationReloadConvertService()
                .showNotificationReloadConvert(message);

        if (ReloadConvertOption.RELOAD.equals(option)) {
            reloadWithEncoding(selectedTab, codeArea, codeAreaState, selectedCharset);
        } else if (ReloadConvertOption.CONVERT.equals(option)) {
            convertToEncoding(codeArea, codeAreaState, selectedCharset);
        }
    }

    /**
     * Re-reads the file from disk using the given charset and shows it in the editor. The file itself is not modified.
     */
    private void reloadWithEncoding(Tab tab, CodeArea codeArea, CodeAreaState.IndividualState codeAreaState, Charset charset) {
        try {
            String content = new String(Files.readAllBytes(codeAreaState.getOpenedFile().toPath()), charset);
            // Strip BOM if present
            if (content.startsWith("\uFEFF")) {
                content = content.substring(1);
            }

            // The editor now mirrors the disk again, so the replacement must not mark the tab as modified
            codeAreaState.setJustOpenedFile(true);
            codeArea.replaceText(content);
            codeAreaState.setJustOpenedFile(false);
            codeArea.moveTo(0);
            codeArea.requestFollowCaret();

            reapplyHighlighting(codeArea, codeAreaState);

            codeAreaState.setSaved(true);
            tab.setText(codeAreaState.getOpenedFile().getName());
            UIState.instance.getTitleBarLabel().setText(codeAreaState.getOpenedFile().getName());

            codeAreaState.setCharset(charset);
            encodingMenuButton.setText(charset.displayName());
        } catch (Exception e) {
            ServiceState.instance.getNotificationService().showNotificationOk("Error while trying to re-open the file with the selected encoding.");
        }
    }

    /**
     * Re-saves the editor content to the opened file using the given charset.
     * The file is left untouched if the content cannot be represented in that charset.
     */
    private void convertToEncoding(CodeArea codeArea, CodeAreaState.IndividualState codeAreaState, Charset charset) {
        ServiceState serviceState = ServiceState.instance;

        // Encode up front so that a failure cannot leave a truncated file behind
        try {
            charset.newEncoder().encode(CharBuffer.wrap(codeAreaState.getContent()));
        } catch (CharacterCodingException | UnsupportedOperationException e) {
            serviceState.getNotificationService().showNotificationOk("The file contains characters that cannot be represented in " + charset.displayName() + ". Nothing was changed.");
            return;
        }

        Charset previousCharset = codeAreaState.getCharset();
        codeAreaState.setCharset(charset);

        boolean saved;
        try {
            saved = serviceState.getFileService().saveFile();
        } catch (RuntimeException e) {
            // saveFile already told the user about the error
            saved = false;
        }

        if (saved) {
            reapplyHighlighting(codeArea, codeAreaState);
            encodingMenuButton.setText(charset.displayName());
        } else {
            codeAreaState.setCharset(previousCharset);
        }
    }

    /**
     * Recomputes the syntax highlighting (from the grammar matching the file extension) so that the
     * tab keeps its code style after the encoding changed.
     */
    private void reapplyHighlighting(CodeArea codeArea, CodeAreaState.IndividualState codeAreaState) {
        if (codeAreaState.getGrammar() != null) {
            ServiceState.instance.getGrammarService().resetCodeAreaStyle(codeArea, codeAreaState);
        }
    }
}
