package com.bwxor.piejfx;

import com.bwxor.piejfx.constants.AppDirConstants;
import com.bwxor.piejfx.controller.impl.EditorViewController;
import com.bwxor.piejfx.state.HostServicesState;
import com.bwxor.piejfx.state.ServiceState;
import com.bwxor.piejfx.state.StageState;
import com.bwxor.piejfx.state.ThemeState;
import javafx.animation.AnimationTimer;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

import java.io.IOException;
import java.util.Objects;

public class Application extends javafx.application.Application {
    private Image icon;

    @Override
    public void init() {
        ServiceState serviceState = ServiceState.instance;

        Font.loadFont(serviceState.getResourceService().getResourceByName("config/fonts/JetBrainsMono-Regular.ttf").toExternalForm(), 10);
        Font.loadFont(serviceState.getResourceService().getResourceByName("config/fonts/SegoeUISymbol.ttf").toExternalForm(), 10);
        Font.loadFont(serviceState.getResourceService().getResourceByName("config/fonts/SegoeUI.ttf").toExternalForm(), 10);
        Font.loadFont(serviceState.getResourceService().getResourceByName("config/fonts/SegoeUIBold.ttf").toExternalForm(), 10);
        Font.loadFont(serviceState.getResourceService().getResourceByName("config/fonts/TablerFilled.ttf").toExternalForm(), 10);
        Font.loadFont(serviceState.getResourceService().getResourceByName("config/fonts/TablerOutline.ttf").toExternalForm(), 10);

        serviceState.getConfigurationService().createConfigDirectoryStructure();
        serviceState.getRepositoriesConfigService().ensureFileExists();
        serviceState.getPluginEnabledConfigService().ensureFileExists();
        ThemeState.instance.setThemes(serviceState.getThemeService().getThemes());
        serviceState.getConfigurationService().loadConfig();

        // Decode the window icon here, off the FX thread, so start() doesn't have to wait for it
        icon = new Image(Objects.requireNonNull(serviceState.getResourceService().getResourceByNameAsStream("img/icons/icon.png")));
    }

    @Override
    public void start(Stage stage) throws IOException {
        ServiceState serviceState = ServiceState.instance;
        HostServicesState.instance.setHostServices(getHostServices());

        StageState.instance.setStage(stage);

        FXMLLoader fxmlLoader = new FXMLLoader(serviceState.getResourceService().getResourceByName("views/editor-view.fxml"));
        Scene scene = new Scene(fxmlLoader.load(), 800, 550);
        EditorViewController controller = fxmlLoader.getController();
        controller.setParameters(getParameters().getRaw());
        controller.handleParameters();
        stage.setTitle("piejfx");
        stage.getIcons().add(icon);
        stage.setScene(scene);
        stage.setOnCloseRequest(e -> serviceState.getStartStopService().close());
        stage.initStyle(StageStyle.TRANSPARENT);
        scene.setFill(Color.TRANSPARENT);
        serviceState.getResizeService().addResizeListener(stage);

        // Add stylesheets before show() so the window is styled once, on its first layout
        scene.getStylesheets().add(AppDirConstants.DEFAULT_STYLES_FILE.toUri().toURL().toExternalForm());
        scene.getStylesheets().add(ThemeState.instance.getCurrentTheme().getUrl().toExternalForm());

        stage.show();
        Platform.runLater(controller::focusCodeArea);

        // Start plugins after the first frame so their work doesn't compete with window creation
        new AnimationTimer() {
            @Override
            public void handle(long now) {
                stop();
                controller.loadPlugins();
            }
        }.start();
    }
}
