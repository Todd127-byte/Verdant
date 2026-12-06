package com.verdant.app.viewmodels;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import com.verdant.app.models.VerdantNotification;
import com.verdant.app.repositories.MonitoringRepository;

import java.util.List;

/**
 * ViewModel for NotificationsFragment supporting read/unread acknowledgement without altering events.
 */
public class NotificationsViewModel extends AndroidViewModel {

    private final MonitoringRepository repository;

    public NotificationsViewModel(@NonNull Application application) {
        super(application);
        this.repository = MonitoringRepository.getInstance(application);
    }

    public LiveData<List<VerdantNotification>> getNotifications() {
        return repository.getNotifications();
    }

    public void markRead(String notificationId) {
        repository.markNotificationRead(notificationId);
    }

    public void markAllRead() {
        repository.markAllNotificationsRead();
    }
}
