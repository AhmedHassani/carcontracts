package com.ahd.backend.carcontracts.notification.service;

import com.ahd.backend.carcontracts.appuser.repository.UserRepository;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.Message;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.Notification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class FCMService {

    private final FirebaseMessaging firebaseMessaging;
    private final UserRepository userRepository;

    @org.springframework.scheduling.annotation.Async("fcmExecutor")
    public void sendNotification(String token, String title, String body) {
        if (token == null || token.isEmpty()) {
            log.debug("Skipping FCM notification: no token for the target user");
            return;
        }

        try {
            Notification notification = Notification.builder()
                    .setTitle(title)
                    .setBody(body)
                    .build();

            Message message = Message.builder()
                    .setToken(token)
                    .setNotification(notification)
                    .putData("click_action", "FLUTTER_NOTIFICATION_CLICK")
                    .putData("title", title)
                    .putData("body", body)
                    .putData("timestamp", String.valueOf(System.currentTimeMillis()))
                    .build();

            String response = firebaseMessaging.send(message);
            log.debug("FCM message sent: {}", response);

        } catch (FirebaseMessagingException e) {
            handleMessagingError(token, e);
        } catch (Exception e) {
            log.error("Unexpected error while sending FCM notification: {}", e.getMessage(), e);
        }
    }

    /**
     * A token stops being deliverable once the browser clears its storage, the
     * notification permission is revoked, or Firebase rotates it. Firebase keeps
     * reporting those sends as failures forever unless the dead token is removed,
     * so drop it here instead of retrying it on every notification.
     */
    private void handleMessagingError(String token, FirebaseMessagingException e) {
        MessagingErrorCode errorCode = e.getMessagingErrorCode();

        if (errorCode == MessagingErrorCode.UNREGISTERED
                || errorCode == MessagingErrorCode.INVALID_ARGUMENT) {
            int cleared = userRepository.clearFcmToken(token);
            log.warn("Dropped stale FCM token ({}), cleared from {} user(s)", errorCode, cleared);
            return;
        }

        if (errorCode == MessagingErrorCode.SENDER_ID_MISMATCH) {
            log.error("FCM sender ID mismatch: the token was issued by a different Firebase project");
            return;
        }

        log.error("Failed to send FCM notification ({}): {}", errorCode, e.getMessage());
    }
}
