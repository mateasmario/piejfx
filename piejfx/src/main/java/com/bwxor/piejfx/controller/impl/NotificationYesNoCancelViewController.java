package com.bwxor.piejfx.controller.impl;

import com.bwxor.piejfx.controller.MovableViewController;
import com.bwxor.plugin.type.NotificationYesNoCancelOption;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.TextArea;
import javafx.stage.Stage;

public class NotificationYesNoCancelViewController extends MovableViewController {
    @FXML
    private TextArea notificationText;
    @FXML
    private Button buttonYes;

    private NotificationYesNoCancelOption pickedOption;

    @FXML
    public void initialize() {
        Platform.runLater(buttonYes::requestFocus);
    }

    public NotificationYesNoCancelOption getPickedOption() {
        return pickedOption;
    }

    public void setPickedOption(NotificationYesNoCancelOption pickedOption) {
        this.pickedOption = pickedOption;
    }

    public void setNotificationText(String text) {
        notificationText.setText(text);
    }

    @FXML
    public void onCloseButtonClick() {
        pickedOption = NotificationYesNoCancelOption.CANCEL;
        super.onCloseButtonClick();
    }

    @FXML
    public void onYesButtonClickEvent() {
        pickedOption = NotificationYesNoCancelOption.YES;
        ((Stage) notificationText.getScene().getWindow()).close();
    }

    @FXML
    public void onNoButtonClickEvent() {
        pickedOption = NotificationYesNoCancelOption.NO;
        ((Stage) notificationText.getScene().getWindow()).close();
    }

    @FXML
    public void onCancelButtonClickEvent() {
        pickedOption = NotificationYesNoCancelOption.CANCEL;
        ((Stage) notificationText.getScene().getWindow()).close();
    }
}
