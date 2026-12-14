package com.bwxor.piejfx.controller.impl;

import com.bwxor.piejfx.controller.MovableViewController;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.TextArea;

public class NotificationOkViewController extends MovableViewController {
    @FXML
    private TextArea notificationText;
    @FXML
    private Button buttonOk;

    @FXML
    public void initialize() {
        Platform.runLater(buttonOk::requestFocus);
    }

    public void setNotificationText(String text) {
        notificationText.setText(text);
    }

    @FXML
    public void onOkButtonClickEvent() {
        super.onCloseButtonClick();
    }
}
