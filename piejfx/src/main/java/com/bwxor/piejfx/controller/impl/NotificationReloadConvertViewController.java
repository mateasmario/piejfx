package com.bwxor.piejfx.controller.impl;

import com.bwxor.piejfx.controller.MovableViewController;
import com.bwxor.piejfx.type.ReloadConvertOption;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.TextArea;
import javafx.stage.Stage;

public class NotificationReloadConvertViewController extends MovableViewController {
    @FXML
    private TextArea notificationText;
    @FXML
    private Button buttonReload;

    private ReloadConvertOption pickedOption = ReloadConvertOption.CANCEL;

    @FXML
    public void initialize() {
        Platform.runLater(buttonReload::requestFocus);
    }

    public ReloadConvertOption getPickedOption() {
        return pickedOption;
    }

    public void setPickedOption(ReloadConvertOption pickedOption) {
        this.pickedOption = pickedOption;
    }

    public void setNotificationText(String text) {
        notificationText.setText(text);
    }

    @FXML
    public void onCloseButtonClick() {
        pickedOption = ReloadConvertOption.CANCEL;
        super.onCloseButtonClick();
    }

    @FXML
    public void onReloadButtonClickEvent() {
        pickedOption = ReloadConvertOption.RELOAD;
        ((Stage) notificationText.getScene().getWindow()).close();
    }

    @FXML
    public void onConvertButtonClickEvent() {
        pickedOption = ReloadConvertOption.CONVERT;
        ((Stage) notificationText.getScene().getWindow()).close();
    }

    @FXML
    public void onCancelButtonClickEvent() {
        pickedOption = ReloadConvertOption.CANCEL;
        ((Stage) notificationText.getScene().getWindow()).close();
    }
}
