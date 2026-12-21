package com.mediintel.service;

import com.mediintel.dto.PagedResponse;
import com.mediintel.dto.notification.CreateNotificationRequest;
import com.mediintel.dto.notification.NotificationDto;
import com.mediintel.entity.*;
import com.mediintel.exception.BadRequestException;
import com.mediintel.exception.ResourceNotFoundException;
import com.mediintel.repository.NotificationRepository;
import com.mediintel.repository.UserRepository;
import com.mediintel.security.CustomUserDetails;
import com.mediintel.util.RequestUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final String providerMode;
    private final String twilioAccountSid;
    private final String twilioAuthToken;
    private final String twilioFromNumber;

    public NotificationService(
            NotificationRepository notificationRepository,
            UserRepository userRepository,
            @Value("${NOTIFICATION_PROVIDER:mock}") String providerMode,
            @Value("${TWILIO_ACCOUNT_SID:}") String twilioAccountSid,
            @Value("${TWILIO_AUTH_TOKEN:}") String twilioAuthToken,
            @Value("${TWILIO_FROM_NUMBER:}") String twilioFromNumber
    ) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.providerMode = providerMode;
        this.twilioAccountSid = twilioAccountSid;
        this.twilioAuthToken = twilioAuthToken;
        this.twilioFromNumber = twilioFromNumber;
    }

    @Transactional
    public NotificationDto sendNotification(CreateNotificationRequest request) {
        if (request.recipientUserId() == null && RequestUtils.trimToNull(request.recipientRole()) == null) {
            throw new BadRequestException("Either recipientUserId or recipientRole must be provided");
        }
        String dedup = RequestUtils.trimToNull(request.dedupKey());
        if (dedup != null && notificationRepository.existsByDedupKey(dedup)) {
            throw new BadRequestException("Duplicate notification suppressed for dedupKey: " + dedup);
        }

        User recipient = request.recipientUserId() != null
                ? userRepository.findById(request.recipientUserId())
                        .orElseThrow(() -> new ResourceNotFoundException("Recipient user not found: " + request.recipientUserId()))
                : null;

        NotificationChannel channel = request.channel() != null ? request.channel() : NotificationChannel.IN_APP;

        Notification notification = new Notification();
        notification.setRecipientUser(recipient);
        notification.setRecipientRole(RequestUtils.trimToNull(request.recipientRole()));
        notification.setTitle(request.title().trim());
        notification.setMessage(request.message().trim());
        notification.setAlertType(request.alertType().trim().toUpperCase());
        notification.setChannel(channel);
        notification.setDedupKey(dedup);
        notification.setIsRead(false);

        dispatchExternalIfNeeded(notification, recipient);
        return NotificationDto.from(notificationRepository.save(notification));
    }

    @Transactional
    public boolean createAlertIfNotDuplicate(
            User recipientUser,
            String recipientRole,
            String title,
            String message,
            String alertType,
            String dedupKey
    ) {
        if (dedupKey != null && notificationRepository.existsByDedupKey(dedupKey)) {
            return false;
        }
        Notification notification = new Notification();
        notification.setRecipientUser(recipientUser);
        notification.setRecipientRole(recipientRole);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setAlertType(alertType);
        notification.setChannel(NotificationChannel.IN_APP);
        notification.setDeliveryStatus(DeliveryStatus.SENT);
        notification.setSentAt(LocalDateTime.now());
        notification.setIsRead(false);
        notification.setDedupKey(dedupKey);
        notificationRepository.save(notification);
        return true;
    }

    @Transactional(readOnly = true)
    public PagedResponse<NotificationDto> getMyNotifications(
            CustomUserDetails currentUser,
            boolean unreadOnly,
            Pageable pageable
    ) {
        Page<NotificationDto> page = notificationRepository
                .findForRecipient(currentUser.getUserId(), currentUser.getRole().name(), unreadOnly, pageable)
                .map(NotificationDto::from);
        return PagedResponse.from(page);
    }

    @Transactional
    public NotificationDto markAsRead(Long id, CustomUserDetails currentUser) {
        Notification notification = notificationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found with id: " + id));
        boolean isUserRecipient = notification.getRecipientUser() != null
                && notification.getRecipientUser().getId().equals(currentUser.getUserId());
        boolean isRoleBroadcast = notification.getRecipientUser() == null
                && currentUser.getRole().name().equalsIgnoreCase(notification.getRecipientRole());
        if (!isUserRecipient && !isRoleBroadcast && currentUser.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("Not authorized to mark this notification as read");
        }
        notification.setIsRead(true);
        return NotificationDto.from(notificationRepository.save(notification));
    }

    private void dispatchExternalIfNeeded(Notification notification, User recipient) {
        if (notification.getChannel() == NotificationChannel.IN_APP) {
            notification.setDeliveryStatus(DeliveryStatus.SENT);
            notification.setSentAt(LocalDateTime.now());
            return;
        }

        if ("mock".equalsIgnoreCase(providerMode)) {
            log.info("[MOCK-{}] To={} Title={}", notification.getChannel(),
                    recipient != null ? recipient.getEmail() : notification.getRecipientRole(),
                    notification.getTitle());
            notification.setDeliveryStatus(DeliveryStatus.SENT);
            notification.setSentAt(LocalDateTime.now());
            return;
        }

        if (notification.getChannel() == NotificationChannel.SMS && "twilio".equalsIgnoreCase(providerMode)) {
            if (recipient == null || recipient.getPhone() == null || twilioAccountSid.isBlank() || twilioAuthToken.isBlank()) {
                notification.setDeliveryStatus(DeliveryStatus.FAILED);
                notification.setErrorMessage("Twilio credentials or recipient phone number missing");
                return;
            }
            try {
                sendTwilioSms(recipient.getPhone(), notification.getTitle() + ": " + notification.getMessage());
                notification.setDeliveryStatus(DeliveryStatus.SENT);
                notification.setSentAt(LocalDateTime.now());
            } catch (Exception ex) {
                notification.setDeliveryStatus(DeliveryStatus.FAILED);
                notification.setErrorMessage(ex.getMessage() != null ? ex.getMessage().substring(0, Math.min(280, ex.getMessage().length())) : "SMS delivery error");
            }
            return;
        }

        notification.setDeliveryStatus(DeliveryStatus.SKIPPED);
        notification.setErrorMessage("External provider '" + providerMode + "' not configured for channel " + notification.getChannel());
    }

    private void sendTwilioSms(String toPhone, String body) throws Exception {
        String form = "To=" + URLEncoder.encode(toPhone, StandardCharsets.UTF_8)
                + "&From=" + URLEncoder.encode(twilioFromNumber, StandardCharsets.UTF_8)
                + "&Body=" + URLEncoder.encode(body, StandardCharsets.UTF_8);
        String basicAuth = Base64.getEncoder().encodeToString((twilioAccountSid + ":" + twilioAuthToken).getBytes(StandardCharsets.UTF_8));
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("https://api.twilio.com/2010-04-01/Accounts/" + twilioAccountSid + "/Messages.json"))
                .header("Authorization", "Basic " + basicAuth)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();
        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            throw new IllegalStateException("Twilio HTTP " + resp.statusCode());
        }
    }
}
