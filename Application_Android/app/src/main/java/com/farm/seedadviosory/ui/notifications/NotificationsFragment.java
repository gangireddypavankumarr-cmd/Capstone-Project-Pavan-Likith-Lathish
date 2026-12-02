package com.farm.seedadviosory.ui.notifications;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.farm.seedadviosory.R;
import com.farm.seedadviosory.data.model.NotificationItem;
import com.farm.seedadviosory.data.remote.ApiService;
import com.farm.seedadviosory.data.remote.RetrofitClient;
import com.farm.seedadviosory.utils.PreferenceManager;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Notifications tab — real weather-driven advisories.
 *
 * Calls GET /api/notifications with the farmer's saved state and
 * district. The backend generates location-specific advisories from
 * the live 10-day forecast. Shows loading, error-with-retry, and
 * empty states; no mock data.
 */
public class NotificationsFragment extends Fragment {

    private LinearLayout container;
    private ProgressBar progressBar;
    private LinearLayout errorView, emptyView;
    private Button btnRetry;
    private PreferenceManager prefs;
    private List<NotificationItem> lastResult;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_notifications, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        prefs = new PreferenceManager(requireContext());

        container  = view.findViewById(R.id.layout_notifications);
        progressBar = view.findViewById(R.id.progress_notifications);
        errorView  = view.findViewById(R.id.layout_notifications_error);
        emptyView  = view.findViewById(R.id.layout_notifications_empty);
        btnRetry   = view.findViewById(R.id.btn_retry_notifications);

        btnRetry.setOnClickListener(v -> fetchNotifications());

        fetchNotifications();
    }

    private void fetchNotifications() {
        String state = prefs.getFarmerState();
        String district = prefs.getFarmerDistrict();

        if (state == null || state.isBlank()) {
            showError("Set your state and district in Edit Profile to receive advisories.");
            return;
        }

        showLoading();

        ApiService apiService = RetrofitClient.getApiService();
        apiService.getNotifications(state, district).enqueue(new Callback<List<NotificationItem>>() {
            @Override
            public void onResponse(@NonNull Call<List<NotificationItem>> call,
                                    @NonNull Response<List<NotificationItem>> response) {
                if (!isAdded()) return;

                if (response.isSuccessful() && response.body() != null) {
                    lastResult = response.body();
                    renderNotifications(lastResult);
                } else {
                    showError("Advisory service returned an error ("
                            + response.code() + ").");
                }
            }

            @Override
            public void onFailure(@NonNull Call<List<NotificationItem>> call, @NonNull Throwable t) {
                if (!isAdded()) return;
                showError("Could not reach the advisory service. Check your connection.");
            }
        });
    }

    // ----------------------------------------------------------------
    // State rendering
    // ----------------------------------------------------------------

    private void showLoading() {
        progressBar.setVisibility(View.VISIBLE);
        container.setVisibility(View.GONE);
        errorView.setVisibility(View.GONE);
        emptyView.setVisibility(View.GONE);
    }

    private void showError(String message) {
        progressBar.setVisibility(View.GONE);
        container.setVisibility(View.GONE);
        emptyView.setVisibility(View.GONE);
        errorView.setVisibility(View.VISIBLE);
        TextView tvError = errorView.findViewById(R.id.tv_notifications_error);
        if (tvError != null) tvError.setText(message);
    }

    private void renderNotifications(List<NotificationItem> notifications) {
        progressBar.setVisibility(View.GONE);
        errorView.setVisibility(View.GONE);

        container.removeAllViews();

        if (notifications == null || notifications.isEmpty()) {
            emptyView.setVisibility(View.VISIBLE);
            container.setVisibility(View.GONE);
            return;
        }

        emptyView.setVisibility(View.GONE);
        container.setVisibility(View.VISIBLE);

        for (NotificationItem notification : notifications) {
            View card = LayoutInflater.from(requireContext())
                    .inflate(R.layout.item_notification, container, false);

            String icon = notification.getIcon() != null ? notification.getIcon() + "  " : "";
            ((TextView) card.findViewById(R.id.tv_title)).setText(icon + safe(notification.getTitle()));
            ((TextView) card.findViewById(R.id.tv_message)).setText(safe(notification.getMessage()));
            ((TextView) card.findViewById(R.id.tv_timestamp)).setText(safe(notification.getTimestamp()));

            container.addView(card);
        }
    }

    private String safe(String s) {
        return s != null ? s : "";
    }
}
