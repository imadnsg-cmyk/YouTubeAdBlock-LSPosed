package com.dev.ytadblock;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.net.Uri;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {

    private static MainActivity activeActivity;
    private WebView webView;
    private EditText searchField;
    private String lastTitle = "";
    private String lastArtist = "";
    private boolean lastPlaying;
    private boolean serviceStarted;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        activeActivity = this;
        requestNotificationPermission();
        createInterface();
        configureWebView();

        if (savedInstanceState != null && webView.restoreState(savedInstanceState) != null) {
            return;
        }
        webView.loadUrl("https://m.youtube.com/");
    }

    private void createInterface() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(15, 18, 24));

        TextView title = new TextView(this);
        title.setText(R.string.app_name);
        title.setTextColor(Color.WHITE);
        title.setTextSize(20);
        title.setGravity(Gravity.CENTER_VERTICAL);
        title.setPadding(dp(16), dp(12), dp(16), dp(4));
        root.addView(title, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView note = new TextView(this);
        note.setText("Separate web player. It does not change the official YouTube app.");
        note.setTextColor(Color.rgb(185, 194, 207));
        note.setTextSize(12);
        note.setPadding(dp(16), 0, dp(16), dp(10));
        root.addView(note, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        searchRow.setPadding(dp(12), 0, dp(12), dp(10));

        searchField = new EditText(this);
        searchField.setSingleLine(true);
        searchField.setHint("Search songs and videos");
        searchField.setTextColor(Color.WHITE);
        searchField.setHintTextColor(Color.rgb(150, 158, 170));
        searchField.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        searchField.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        searchField.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                Color.rgb(115, 130, 150)));
        searchRow.addView(searchField, new LinearLayout.LayoutParams(0, dp(48), 1));

        Button searchButton = new Button(this);
        searchButton.setText("Search");
        searchButton.setOnClickListener(view -> searchYouTube());
        searchRow.addView(searchButton, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(48)));
        searchField.setOnEditorActionListener((view, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                searchYouTube();
                return true;
            }
            return false;
        });
        root.addView(searchRow, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        webView = new WebView(this);
        root.addView(webView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);
    }

    private void configureWebView() {
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        // Notification controls are native user actions, not gestures inside the
        // WebView. Allow the video element to honor those play requests.
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
            CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true);
        }

        webView.setWebChromeClient(new WebChromeClient());
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, android.webkit.WebResourceRequest request) {
                return handleNavigation(request.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleNavigation(Uri.parse(url));
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                installPlaybackObserver();
            }
        });
        webView.addJavascriptInterface(new PlaybackBridge(), "AndroidPlaybackBridge");
    }

    private void searchYouTube() {
        String query = searchField.getText().toString().trim();
        if (query.isEmpty()) return;

        ((InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE))
                .hideSoftInputFromWindow(searchField.getWindowToken(), 0);
        searchField.clearFocus();
        webView.loadUrl("https://m.youtube.com/results?search_query=" + android.net.Uri.encode(query));
    }

    private void installPlaybackObserver() {
        String javascript =
                "(function(){"
                        + "if(window.__backgroundPlayerObserver)return;"
                        + "window.__backgroundPlayerObserver=true;"
                        + "function report(){"
                        + "var video=document.querySelector('video');"
                        + "if(!video){try{AndroidPlaybackBridge.onPlaybackChanged('YouTube','YouTube',false);}catch(e){}return;}"
                        + "var heading=document.querySelector('h1');"
                        + "var title=(heading&&heading.innerText)||document.title.replace(/\\s*-\\s*YouTube$/,'');"
                        + "var artistNode=document.querySelector('#owner #channel-name a, ytd-channel-name a');"
                        + "var artist=artistNode?artistNode.innerText:'YouTube';"
                        + "try{AndroidPlaybackBridge.onPlaybackChanged(title,artist,!video.paused&&!video.ended);}catch(e){}"
                        + "}"
                        + "window.__backgroundPlayerCommand=function(command){"
                        + "var video=document.querySelector('video');"
                        + "if(!video){try{AndroidPlaybackBridge.onPlaybackCommandResult(command,false);}catch(e){}return;}"
                        + "if(command==='pause'){video.pause();report();try{AndroidPlaybackBridge.onPlaybackCommandResult(command,true);}catch(e){}return;}"
                        + "var result=video.play();"
                        + "if(result&&typeof result.then==='function'){"
                        + "result.then(function(){report();try{AndroidPlaybackBridge.onPlaybackCommandResult(command,true);}catch(e){}})"
                        + ".catch(function(){report();try{AndroidPlaybackBridge.onPlaybackCommandResult(command,false);}catch(e){}});"
                        + "}else{report();try{AndroidPlaybackBridge.onPlaybackCommandResult(command,!video.paused);}catch(e){}}"
                        + "};"
                        + "document.addEventListener('play',report,true);"
                        + "document.addEventListener('pause',report,true);"
                        + "setInterval(report,1500);"
                        + "})();";
        webView.evaluateJavascript(javascript, null);
    }

    private boolean handleNavigation(Uri uri) {
        String scheme = uri.getScheme();
        String host = uri.getHost();
        if ("https".equalsIgnoreCase(scheme) && isTrustedPlayerHost(host)) {
            return false;
        }
        if ("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme)) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, uri));
            } catch (android.content.ActivityNotFoundException ignored) {
                // There may be no browser installed to handle the external link.
            }
        }
        return true;
    }

    private boolean isTrustedPlayerHost(String host) {
        if (host == null) return false;
        return host.equals("youtube.com")
                || host.endsWith(".youtube.com")
                || host.equals("youtu.be")
                || host.equals("youtube-nocookie.com")
                || host.endsWith(".youtube-nocookie.com")
                || host.equals("google.com")
                || host.endsWith(".google.com");
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) webView.onResume();
    }

    @Override
    protected void onPause() {
        // Keep the WebView active when the screen locks; the foreground media
        // service supplies the Android media notification while it is playing.
        super.onPause();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        if (webView != null) webView.saveState(outState);
        super.onSaveInstanceState(outState);
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (activeActivity == this) activeActivity = null;
        if (webView != null) {
            webView.removeJavascriptInterface("AndroidPlaybackBridge");
            webView.stopLoading();
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 41);
        }
    }

    public static void sendPlaybackCommand(String command) {
        MainActivity activity = activeActivity;
        if (activity == null || activity.webView == null) return;

        activity.runOnUiThread(() -> {
            if (activity.webView == null) return;
            String safeCommand = "play".equals(command) ? "play" : "pause";
            activity.webView.evaluateJavascript(
                    "(function(){"
                            + "try{"
                            + "if(window.__backgroundPlayerCommand){"
                            + "window.__backgroundPlayerCommand('" + safeCommand + "');"
                            + "}else{AndroidPlaybackBridge.onPlaybackCommandResult('"
                            + safeCommand + "',false);}"
                            + "}catch(e){try{AndroidPlaybackBridge.onPlaybackCommandResult('"
                            + safeCommand + "',false);}catch(ignore){}}"
                            + "})();",
                    null);
        });
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private final class PlaybackBridge {
        @JavascriptInterface
        public void onPlaybackChanged(String title, String artist, boolean playing) {
            String safeTitle = title == null || title.trim().isEmpty() ? "YouTube" : title.trim();
            String safeArtist = artist == null || artist.trim().isEmpty() ? "YouTube" : artist.trim();
            runOnUiThread(() -> {
                if (safeTitle.equals(lastTitle)
                        && safeArtist.equals(lastArtist)
                        && playing == lastPlaying) {
                    return;
                }
                lastTitle = safeTitle;
                lastArtist = safeArtist;
                lastPlaying = playing;
                if (playing) serviceStarted = true;
                if (serviceStarted) {
                    BackgroundPlaybackService.publishState(
                            MainActivity.this, safeTitle, safeArtist, playing);
                }
            });
        }

        @JavascriptInterface
        public void onPlaybackCommandResult(String command, boolean succeeded) {
            runOnUiThread(() -> {
                // Do not mark the notification as playing until WebView confirms
                // that the page actually accepted the play request.
                lastPlaying = succeeded && "play".equals(command);
                if (serviceStarted) {
                    BackgroundPlaybackService.publishState(
                            MainActivity.this, lastTitle, lastArtist, lastPlaying);
                }
            });
        }
    }
}
