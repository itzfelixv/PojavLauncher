package net.kdt.pojavlaunch.authenticator.elyby;

import static net.kdt.pojavlaunch.PojavApplication.sExecutorService;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.kdt.mcgui.ProgressLayout;

import net.kdt.pojavlaunch.R;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.authenticator.listener.DoneListener;
import net.kdt.pojavlaunch.authenticator.listener.ErrorListener;
import net.kdt.pojavlaunch.authenticator.listener.ProgressListener;
import net.kdt.pojavlaunch.authenticator.microsoft.PresentedException;
import net.kdt.pojavlaunch.value.MinecraftAccount;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;

/** Perform Ely.by Yggdrasil authentication, token refresh, and token invalidation. */
public class ElyByBackgroundLogin {
    private static final String TAG = "ElyByAuth";
    private static final String AUTH_BASE_URL = "https://authserver.ely.by/auth";
    private static final String AUTHENTICATE_URL = AUTH_BASE_URL + "/authenticate";
    private static final String VALIDATE_URL = AUTH_BASE_URL + "/validate";
    private static final String REFRESH_URL = AUTH_BASE_URL + "/refresh";
    private static final String INVALIDATE_URL = AUTH_BASE_URL + "/invalidate";
    private static final int TIMEOUT_MS = 10000;

    public static class TwoFactorRequiredException extends RuntimeException {
        public final String username;
        public final String password;

        public TwoFactorRequiredException(String username, String password, String message) {
            super(message);
            this.username = username;
            this.password = password;
        }
    }

    private final boolean mIsRefresh;
    private final String mUsername;
    private final String mPassword;
    private final MinecraftAccount mAccount;

    public ElyByBackgroundLogin(String username, String password) {
        mIsRefresh = false;
        mUsername = username;
        mPassword = password;
        mAccount = null;
    }

    public ElyByBackgroundLogin(MinecraftAccount account) {
        mIsRefresh = true;
        mAccount = account;
        mUsername = account != null ? account.username : null;
        mPassword = null;
    }

    public void performLogin(@Nullable final ProgressListener progressListener,
                             @Nullable final DoneListener doneListener,
                             @Nullable final ErrorListener errorListener) {
        sExecutorService.execute(() -> {
            try {
                MinecraftAccount acc = mIsRefresh
                        ? performRefresh(progressListener)
                        : performNewLogin(progressListener);
                if (doneListener != null) {
                    MinecraftAccount finalAcc = acc;
                    Tools.runOnUiThread(() -> doneListener.onLoginDone(finalAcc));
                }
            } catch (Exception e) {
                Log.e(TAG, "Exception thrown during Ely.by authentication", e);
                if (errorListener != null) {
                    Tools.runOnUiThread(() -> errorListener.onLoginError(e));
                }
            } finally {
                ProgressLayout.clearProgress(ProgressLayout.AUTHENTICATE_MICROSOFT);
            }
        });
    }

    private MinecraftAccount performNewLogin(@Nullable ProgressListener progressListener) throws IOException, JSONException {
        notifyProgress(progressListener, 1);

        String clientToken = UUID.randomUUID().toString();
        MinecraftAccount existing = mUsername != null ? MinecraftAccount.load(mUsername) : null;
        if (existing != null && existing.clientToken != null
                && !existing.clientToken.isEmpty() && !"0".equals(existing.clientToken)) {
            clientToken = existing.clientToken;
        }

        JSONObject agent = new JSONObject();
        agent.put("name", "Minecraft");
        agent.put("version", 1);

        JSONObject payload = new JSONObject();
        payload.put("username", mUsername);
        payload.put("password", mPassword);
        payload.put("clientToken", clientToken);
        payload.put("requestUser", true);
        payload.put("agent", agent);

        HttpResponse resp = postJson(AUTHENTICATE_URL, payload);
        if (resp.code == 401 || resp.code == 403) {
            String errorMessage = extractErrorMessage(resp.body);
            if (errorMessage.toLowerCase(Locale.ROOT).contains("two factor auth")) {
                throw new TwoFactorRequiredException(mUsername, mPassword, errorMessage);
            }
            throw new PresentedException(R.string.elyby_error_invalid_credentials);
        }
        if (resp.code < 200 || resp.code >= 300) {
            throw new IOException("Ely.by authentication failed with HTTP " + resp.code + ": " + resp.message);
        }

        notifyProgress(progressListener, 3);

        JSONObject json = new JSONObject(resp.body);
        String accessToken = json.getString("accessToken");
        String respClientToken = json.optString("clientToken", "");
        if (respClientToken.isEmpty()) {
            respClientToken = clientToken;
        }

        JSONObject selectedProfile = getSelectedProfile(json);
        String profileName = selectedProfile.getString("name");
        String profileId = normalizeUuid(selectedProfile.getString("id"));

        MinecraftAccount acc = MinecraftAccount.load(profileName);
        if (acc == null) {
            acc = new MinecraftAccount();
        }
        acc.username = profileName;
        acc.profileId = profileId;
        acc.accessToken = accessToken;
        acc.clientToken = respClientToken;
        acc.isElyBy = true;
        acc.isMicrosoft = false;
        acc.msaRefreshToken = "0";
        acc.xuid = null;
        acc.updateSkinFace();
        acc.save();

        notifyProgress(progressListener, 5);
        return acc;
    }

    private MinecraftAccount performRefresh(@Nullable ProgressListener progressListener) throws IOException, JSONException {
        if (mAccount == null) {
            throw new IllegalStateException("MinecraftAccount must not be null for refresh");
        }
        notifyProgress(progressListener, 1);

        boolean refreshed = false;
        try {
            JSONObject validatePayload = new JSONObject();
            validatePayload.put("accessToken", mAccount.accessToken);
            validatePayload.put("clientToken", mAccount.clientToken);

            HttpResponse validateResp = postJson(VALIDATE_URL, validatePayload);
            if (validateResp.code >= 200 && validateResp.code < 300) {
                notifyProgress(progressListener, 3);
                notifyProgress(progressListener, 5);
                return mAccount;
            }

            if (validateResp.code != 400 && validateResp.code != 401 && validateResp.code != 403) {
                throw new IOException("Unexpected Ely.by validate HTTP " + validateResp.code + ": " + validateResp.message);
            }

            notifyProgress(progressListener, 3);

            JSONObject refreshPayload = new JSONObject();
            refreshPayload.put("accessToken", mAccount.accessToken);
            refreshPayload.put("clientToken", mAccount.clientToken);
            refreshPayload.put("requestUser", true);

            HttpResponse refreshResp = postJson(REFRESH_URL, refreshPayload);
            if (refreshResp.code == 400 || refreshResp.code == 401 || refreshResp.code == 403) {
                throw new PresentedException(R.string.elyby_error_session_expired);
            }
            if (refreshResp.code < 200 || refreshResp.code >= 300) {
                throw new IOException("Unexpected Ely.by refresh HTTP " + refreshResp.code + ": " + refreshResp.message);
            }

            JSONObject json = new JSONObject(refreshResp.body);
            mAccount.accessToken = json.getString("accessToken");
            String respClientToken = json.optString("clientToken", "");
            if (!respClientToken.isEmpty()) {
                mAccount.clientToken = respClientToken;
            }

            JSONObject selectedProfile = json.optJSONObject("selectedProfile");
            if (selectedProfile != null) {
                String rawId = selectedProfile.optString("id", "");
                if (!rawId.isEmpty()) {
                    mAccount.profileId = normalizeUuid(rawId);
                }
                String newUsername = selectedProfile.optString("name", "");
                String oldUsername = mAccount.username;
                if (!newUsername.isEmpty() && !newUsername.equals(oldUsername)) {
                    File oldAccountFile = new File(Tools.DIR_ACCOUNT_NEW, oldUsername + ".json");
                    if (oldAccountFile.exists()) {
                        oldAccountFile.delete();
                    }
                    File oldSkinFile = new File(Tools.DIR_CACHE, oldUsername + ".png");
                    if (oldSkinFile.exists()) {
                        oldSkinFile.delete();
                    }
                    mAccount.username = newUsername;
                }
            }
            refreshed = true;
        } catch (IOException e) {
            Log.w(TAG, "Network error validating/refreshing Ely.by token; using cached account for offline play", e);
            notifyProgress(progressListener, 3);
            notifyProgress(progressListener, 5);
            return mAccount;
        }

        if (refreshed) {
            mAccount.isElyBy = true;
            mAccount.isMicrosoft = false;
            mAccount.updateSkinFace();
            mAccount.save();
        }
        notifyProgress(progressListener, 5);
        return mAccount;
    }

    public static void invalidateToken(@NonNull MinecraftAccount account) {
        final String accessToken = account.accessToken;
        final String clientToken = account.clientToken;
        final String username = account.username;

        sExecutorService.execute(() -> {
            if (username != null) {
                File skinFile = new File(Tools.DIR_CACHE, username + ".png");
                if (skinFile.exists()) {
                    skinFile.delete();
                }
            }
            if (accessToken == null || accessToken.isEmpty() || "0".equals(accessToken)
                    || clientToken == null || clientToken.isEmpty() || "0".equals(clientToken)) {
                return;
            }
            try {
                JSONObject payload = new JSONObject();
                payload.put("accessToken", accessToken);
                payload.put("clientToken", clientToken);
                postJson(INVALIDATE_URL, payload);
            } catch (Exception e) {
                Log.w(TAG, "Best-effort Ely.by token invalidation failed", e);
            }
        });
    }

    private static void notifyProgress(@Nullable ProgressListener listener, int step) {
        if (listener != null) {
            Tools.runOnUiThread(() -> listener.onLoginProgress(step));
        }
        ProgressLayout.setProgress(ProgressLayout.AUTHENTICATE_MICROSOFT, step * 20);
    }

    private static JSONObject getSelectedProfile(JSONObject json) throws JSONException {
        JSONObject selectedProfile = json.optJSONObject("selectedProfile");
        if (selectedProfile != null) {
            return selectedProfile;
        }
        JSONArray availableProfiles = json.optJSONArray("availableProfiles");
        if (availableProfiles != null && availableProfiles.length() > 0) {
            JSONObject firstProfile = availableProfiles.optJSONObject(0);
            if (firstProfile != null) {
                return firstProfile;
            }
        }
        throw new JSONException("No profile returned by Ely.by");
    }

    private static String normalizeUuid(String rawUuid) {
        if (rawUuid == null) {
            return "00000000-0000-0000-0000-000000000000";
        }
        String stripped = rawUuid.replace("-", "").trim();
        if (stripped.length() == 32) {
            return stripped.replaceFirst(
                    "(\\p{XDigit}{8})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}{12})",
                    "$1-$2-$3-$4-$5"
            );
        }
        return rawUuid;
    }

    private static String extractErrorMessage(String body) {
        if (body == null || body.isEmpty()) {
            return "";
        }
        try {
            JSONObject errorJson = new JSONObject(body);
            return errorJson.optString("errorMessage", "");
        } catch (JSONException e) {
            return "";
        }
    }

    private static HttpResponse postJson(String urlString, JSONObject payload) throws IOException {
        byte[] bodyBytes = payload.toString().getBytes(StandardCharsets.UTF_8);
        URL url = new URL(urlString);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        try {
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("Content-Length", Integer.toString(bodyBytes.length));
            conn.setConnectTimeout(TIMEOUT_MS);
            conn.setReadTimeout(TIMEOUT_MS);
            conn.setUseCaches(false);
            conn.setDoInput(true);
            conn.setDoOutput(true);
            conn.connect();

            try (OutputStream wr = conn.getOutputStream()) {
                wr.write(bodyBytes);
            }

            int code = conn.getResponseCode();
            String message = conn.getResponseMessage();
            InputStream stream = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
            String responseBody = stream != null ? Tools.read(stream) : "";
            return new HttpResponse(code, message, responseBody);
        } finally {
            conn.disconnect();
        }
    }

    private static class HttpResponse {
        final int code;
        final String message;
        final String body;

        HttpResponse(int code, String message, String body) {
            this.code = code;
            this.message = message;
            this.body = body;
        }
    }
}
