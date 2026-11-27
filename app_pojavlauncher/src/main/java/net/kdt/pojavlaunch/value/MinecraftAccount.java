package net.kdt.pojavlaunch.value;


import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.util.Base64;
import android.util.Log;

import androidx.annotation.Keep;

import com.google.gson.*;

import net.kdt.pojavlaunch.*;
import net.kdt.pojavlaunch.utils.DownloadUtils;
import net.kdt.pojavlaunch.utils.FileUtils;

import org.apache.commons.io.IOUtils;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.Locale;

@SuppressWarnings("IOStreamConstructor")
@Keep
public class MinecraftAccount {
    public String accessToken = "0"; // access token
    public String clientToken = "0"; // clientID: refresh and invalidate
    public String profileId = "00000000-0000-0000-0000-000000000000"; // profile UUID, for obtaining skin
    public String username = "Steve";
    public String selectedVersion = "1.7.10";
    public boolean isMicrosoft = false;
    public boolean isElyBy = false;
    public String msaRefreshToken = "0";
    public String xuid;
    public long expiresAt;
    public String skinFaceBase64;
    private Bitmap mFaceCache;

    public void clearSkinFaceCache() {
        mFaceCache = null;
    }

    void updateSkinFace(String uuid) {
        if (isElyBy) {
            updateElyBySkinFace();
            return;
        }
        try {
            File skinFile = getSkinFaceFile(username);
            Tools.downloadFile("https://mc-heads.net/head/" + uuid + "/100", skinFile.getAbsolutePath());
            mFaceCache = null;

            Log.i("SkinLoader", "Update skin face success");
        } catch (IOException e) {
            // Skin refresh limit, no internet connection, etc...
            // Simply ignore updating skin face
            Log.w("SkinLoader", "Could not update skin face", e);
        }
    }

    private void updateElyBySkinFace() {
        HttpURLConnection conn = null;
        InputStream is = null;
        Bitmap fullSkin = null;
        Bitmap faceBitmap = null;
        try {
            String urlStr = "https://skinsystem.ely.by/skins/" + URLEncoder.encode(username, "UTF-8") + ".png";
            for (int redirectCount = 0; redirectCount <= 5; redirectCount++) {
                URL url = new URL(urlStr);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestProperty("User-Agent", DownloadUtils.USER_AGENT);
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(10000);
                conn.setInstanceFollowRedirects(false);
                int code = conn.getResponseCode();
                if (code == HttpURLConnection.HTTP_MOVED_PERM
                        || code == HttpURLConnection.HTTP_MOVED_TEMP
                        || code == 307 || code == 308) {
                    String location = conn.getHeaderField("Location");
                    conn.disconnect();
                    conn = null;
                    if (location == null || location.isEmpty()) {
                        Log.w("SkinLoader", "Ely.by skin redirect missing Location header");
                        return;
                    }
                    if (redirectCount == 5) {
                        Log.w("SkinLoader", "Too many redirects fetching Ely.by skin");
                        return;
                    }
                    URL nextUrl = new URL(url, location);
                    // Upgrade http:// redirects on ely.by to https:// for Android API 34 cleartext compliance
                    if ("http".equalsIgnoreCase(nextUrl.getProtocol())) {
                        String host = nextUrl.getHost();
                        if (host != null && (host.equalsIgnoreCase("ely.by")
                                || host.toLowerCase(Locale.ROOT).endsWith(".ely.by"))) {
                            int port = nextUrl.getPort() == 80 ? -1 : nextUrl.getPort();
                            nextUrl = new URL("https", host, port, nextUrl.getFile());
                        }
                    }
                    urlStr = nextUrl.toString();
                    continue;
                }
                if (code != HttpURLConnection.HTTP_OK) {
                    Log.w("SkinLoader", "Ely.by skin request returned HTTP " + code);
                    return;
                }
                break;
            }
            if (conn == null) return;
            is = conn.getInputStream();
            fullSkin = BitmapFactory.decodeStream(is);
            if (fullSkin == null) {
                Log.w("SkinLoader", "Could not decode Ely.by skin bitmap");
                return;
            }
            int width = fullSkin.getWidth();
            int height = fullSkin.getHeight();
            if (width < 8 || height < width / 2) {
                Log.w("SkinLoader", "Unexpected Ely.by skin dimensions: " + width + "x" + height);
                return;
            }

            int size = width / 8;
            int y = width / 8;
            Rect faceRect = new Rect(width / 8, y, width / 8 + size, y + size);
            Rect hatRect = new Rect(5 * width / 8, y, 5 * width / 8 + size, y + size);
            Rect dstRect = new Rect(0, 0, 64, 64);

            faceBitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(faceBitmap);
            Paint paint = new Paint();
            paint.setFilterBitmap(false);
            canvas.drawBitmap(fullSkin, faceRect, dstRect, paint);
            canvas.drawBitmap(fullSkin, hatRect, dstRect, paint);

            File skinFile = getSkinFaceFile(username);
            FileUtils.ensureParentDirectory(skinFile);
            try (FileOutputStream fos = new FileOutputStream(skinFile)) {
                faceBitmap.compress(Bitmap.CompressFormat.PNG, 100, fos);
            }
            mFaceCache = null;
            Log.i("SkinLoader", "Update Ely.by skin face success");
        } catch (IOException e) {
            Log.w("SkinLoader", "Could not update Ely.by skin face", e);
        } finally {
            if (is != null) {
                try {
                    is.close();
                } catch (IOException ignored) {
                }
            }
            if (conn != null) {
                conn.disconnect();
            }
            if (fullSkin != null) {
                fullSkin.recycle();
            }
            if (faceBitmap != null) {
                faceBitmap.recycle();
            }
        }
    }

    public boolean isLocal(){
        return accessToken.equals("0") && !username.startsWith("Demo.");
    }

    public boolean isDemo(){
        return username.startsWith("Demo.");
    }
    
    public void updateSkinFace() {
        updateSkinFace(profileId);
    }
    
    public String save(String outPath) throws IOException {
        Tools.write(outPath, Tools.GLOBAL_GSON.toJson(this));
        return username;
    }
    
    public String save() throws IOException {
        return save(Tools.DIR_ACCOUNT_NEW + "/" + username + ".json");
    }
    
    public static MinecraftAccount parse(String content) throws JsonSyntaxException {
        return Tools.GLOBAL_GSON.fromJson(content, MinecraftAccount.class);
    }

    public static MinecraftAccount load(String name) {
        if(!accountExists(name)) return null;
        try {
            MinecraftAccount acc = parse(Tools.read(Tools.DIR_ACCOUNT_NEW + "/" + name + ".json"));
            if (acc.accessToken == null) {
                acc.accessToken = "0";
            }
            if (acc.clientToken == null) {
                acc.clientToken = "0";
            }
            if (acc.profileId == null) {
                acc.profileId = "00000000-0000-0000-0000-000000000000";
            }
            if (acc.username == null) {
                acc.username = "0";
            }
            if (acc.selectedVersion == null) {
                acc.selectedVersion = "1.7.10";
            }
            if (acc.msaRefreshToken == null) {
                acc.msaRefreshToken = "0";
            }
            return acc;
        } catch(IOException | JsonSyntaxException e) {
            Log.e(MinecraftAccount.class.getName(), "Caught an exception while loading the profile",e);
            return null;
        }
    }

    public Bitmap getSkinFace(){
        if(isLocal()) return null;

        File skinFaceFile = getSkinFaceFile(username);
        if (!skinFaceFile.exists()) {
            // Legacy version, storing the head inside the json as base 64
            if(skinFaceBase64 == null) return null;
            byte[] faceIconBytes = Base64.decode(skinFaceBase64, Base64.DEFAULT);
            return BitmapFactory.decodeByteArray(faceIconBytes, 0, faceIconBytes.length);
        } else {
            if(mFaceCache == null) {
                mFaceCache = BitmapFactory.decodeFile(skinFaceFile.getAbsolutePath());
            }
        }

        return mFaceCache;
    }

    public static Bitmap getSkinFace(String username) {
        return BitmapFactory.decodeFile(getSkinFaceFile(username).getAbsolutePath());
    }

    private static File getSkinFaceFile(String username) {
        return new File(Tools.DIR_CACHE, username + ".png");
    }

    private static boolean accountExists(String username){
        return new File(Tools.DIR_ACCOUNT_NEW + "/" + username + ".json").exists();
    }
}
