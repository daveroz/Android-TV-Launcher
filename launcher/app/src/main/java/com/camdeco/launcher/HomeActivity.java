package com.camdeco.launcher;

import android.Manifest;
import android.app.Activity;
import android.app.ActivityOptions;
import android.app.PendingIntent;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.leanback.widget.BaseGridView;
import androidx.leanback.widget.VerticalGridView;
import androidx.recyclerview.widget.RecyclerView;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * The home screen. Layout after the Apple TV app: the focused app fills the screen as the hero,
 * a pill of tabs sits on top, and rows of cards run along the bottom. Streaming apps fill the hero
 * with their shows, and whatever is playing gets its own row. The Apps tab shows every app in a
 * grid, where the order can be changed.
 *
 * It's drawn in Nova, Worldly's visual language: a black room (StageView) lit by a scene, the colour of the focused
 * app or of the album cover playing (Nova's ice at rest); chrome of deep navy glass with the remote's focus lit in ice
 * ({@link Glass}); Futura 100; and Nova's face in the top bar.
 */
public class HomeActivity extends Activity implements CardAdapter.Listener, Scene.Holder {
    static final int COLUMNS = 5;
    /** Google Play Store, opened from the top bar. */
    static final String PLAY_STORE = "com.android.vending";
    private static final int REQUEST_SOUND = 1;
    /**
     * Players drop their session for a moment between songs or while buffering. Wait this long
     * before hiding the player and leaving the song, so a blip doesn't look like the song ended.
     */
    static final long TRACK_GONE_MS = 1500;
    private static final int PAGE_HOME = 0;
    private static final int PAGE_APPS = 1;
    /** Wait for the remote to settle before swapping the big hero art. */
    private static final long HERO_DELAY_MS = 120;

    private final ExecutorService loader = Executors.newSingleThreadExecutor();
    private final ExecutorService imageLoader = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    private AppRepository repo;
    private ImageCache images;
    private NowPlaying nowPlaying;
    Hero hero;
    private RowsAdapter rowsAdapter;
    private CardAdapter appsAdapter;
    private VerticalGridView rows;
    private VerticalGridView appsGrid;
    private View appsPage;
    private View empty;
    private TextView hint;
    private TabBar tabs;
    private StageView stage;
    /** Nova's face in the top bar: it wakes with the remote and smiles at a new song. */
    Face face;
    private TextView appsCount;
    /** The light on screen, and Home's light (kept while the Apps page shows house light). */
    private Scene scene = Scene.idle();
    private Scene homeScene = Scene.idle();
    /** The title of the row whose card has focus, lit in the scene's colour. */
    private TextView activeRowTitle;
    private View tabHome;
    private View tabApps;
    private View npBar;
    private View npOpen;
    private ImageView npArt;
    private TextView npTitle;
    private ImageButton npPlay;
    private View storeButton;
    /** What the TV is playing, for the sound wave under the song. */
    SoundWave soundWave;
    /** The cover whose colours light the stage while it plays. */
    private Bitmap sceneArt;
    /** The app whose cover lit the stage last, and the app's own colour to fall back to if a cover doesn't come. */
    private String sceneApp;
    private final Runnable sceneWithoutCover = this::lightWithoutCover;
    /** Another app's media stayed in front: the player's card stops showing its song. */
    private final Runnable otherPlayerCheck = this::checkOtherPlayer;
    private boolean resumed;
    /** The song in the mini player, so a moment without its cover doesn't swap in the app icon. */
    private String playerSong;
    /** Whether the mini player shows a cover (not the app's icon), and from which app. */
    private boolean playerHasCover;
    private String playerApp;
    /** No cover came for the mini player's new song: the app's icon stands in. */
    private final Runnable playerIconInstead = () -> {
        NowPlaying.Track now = nowPlaying.track();
        if (isDestroyed() || now == null || now.art != null || !now.song().equals(playerSong)) return;
        npArt.setImageDrawable(appIcon(now.packageName));
        playerHasCover = false;
    };
    private boolean trackGoneSoon;
    private final Runnable trackGone = this::onTrackGone;

    private List<AppEntry> allApps = new ArrayList<>();
    private int page = PAGE_HOME;
    private boolean loaded;
    /** Package of the card being moved, or null when not moving. */
    private String movingPackage;
    AppEntry heroApp;
    /** Whether the hero is showing what's playing (for the mini player, or the player app's card). */
    private boolean heroShowsTrack;

    private final Runnable heroUpdate = () -> {
        // Follow whichever card has focus now, not the one that asked: the rows can refresh in
        // between (hiding an app), and the hero must always match the highlighted card.
        AppEntry focused = focusedApp();
        if (focused != null && focused != heroApp && page == PAGE_HOME) showHero(focused);
    };
    private final Runnable hideHint = () -> hint.animate().alpha(0f).setDuration(300).start();

    private final Hero.Images heroImages = new Hero.Images() {
        @Override
        public Bitmap cached(String url) {
            return images.cached(url);
        }

        @Override
        public void load(String url, Consumer<Bitmap> done) {
            if (imageLoader.isShutdown()) return;
            imageLoader.execute(() -> {
                Bitmap bitmap = images.load(url);
                main.post(() -> {
                    if (bitmap != null && !isDestroyed()) done.accept(bitmap);
                });
            });
        }
    };

    private final BroadcastReceiver packageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            reload();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);
        repo = new AppRepository(this);
        images = new ImageCache(this);
        nowPlaying = new NowPlaying(this, main, this::onNowPlayingChanged);
        hero = new Hero(this, main);
        soundWave = new SoundWave(this);
        hero.setWaveSource(soundWave);

        stage = findViewById(R.id.stage);
        stage.setLevelSource(findViewById(R.id.hero_show));
        appsPage = findViewById(R.id.apps_page);
        appsCount = findViewById(R.id.apps_count);
        empty = findViewById(R.id.empty);
        hint = findViewById(R.id.hint);
        tabs = findViewById(R.id.tabs);
        tabHome = findViewById(R.id.tab_home);
        tabApps = findViewById(R.id.tab_apps);
        dressChrome();
        face.setBeat(soundWave.beat()); // Nova nods along to what's playing (3.02)

        // Mini player in the top bar.
        npBar = findViewById(R.id.np_bar);
        npOpen = findViewById(R.id.np_open);
        npArt = findViewById(R.id.np_art);
        npArt.setClipToOutline(true);
        npTitle = findViewById(R.id.np_title);
        npPlay = findViewById(R.id.np_play);
        npOpen.setOnClickListener(v -> openPlayer());
        npPlay.setOnClickListener(v -> nowPlaying.playPause());
        findViewById(R.id.np_next).setOnClickListener(v -> nowPlaying.next());
        npOpen.setOnFocusChangeListener((v, focused) -> {
            NowPlaying.Track track = nowPlaying.track();
            if (focused && track != null && page == PAGE_HOME) showTrackHero(track);
        });

        // Home: the focused row always sits just under the hero's text; rows above it scroll up
        // over the hero, which fades away.
        rows = findViewById(R.id.rows);
        rows.setWindowAlignment(BaseGridView.WINDOW_ALIGN_BOTH_EDGE);
        rows.setWindowAlignmentOffsetPercent(BaseGridView.WINDOW_ALIGN_OFFSET_PERCENT_DISABLED);
        rows.setWindowAlignmentOffset(getResources().getDimensionPixelSize(R.dimen.rows_top));
        rows.setItemAlignmentOffsetPercent(0);
        rowsAdapter = new RowsAdapter(this);
        rows.setAdapter(rowsAdapter);
        rows.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(RecyclerView view, int dx, int dy) {
                updateHeroFade();
            }
        });

        // Apps: every app in a grid.
        appsGrid = findViewById(R.id.apps_grid);
        appsGrid.setNumColumns(COLUMNS);
        appsGrid.setHorizontalSpacing(getResources().getDimensionPixelSize(R.dimen.card_gap));
        appsAdapter = new CardAdapter(this, true);
        appsGrid.setAdapter(appsAdapter);

        tabs.setSelectedTab(tabHome);
        tabHome.setOnFocusChangeListener((v, focused) -> {
            if (focused) showPage(PAGE_HOME);
        });
        tabApps.setOnFocusChangeListener((v, focused) -> {
            if (focused) showPage(PAGE_APPS);
        });
        tabHome.setOnClickListener(v -> focusContent());
        tabApps.setOnClickListener(v -> focusContent());
        storeButton = findViewById(R.id.tab_store);
        storeButton.setOnClickListener(v -> openPackage(PLAY_STORE));
        findViewById(R.id.tab_settings).setOnClickListener(v -> showLauncherOptions());

        // Refresh when apps are installed, removed, updated, enabled or disabled.
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_PACKAGE_ADDED);
        filter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        filter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        filter.addAction(Intent.ACTION_PACKAGE_REPLACED);
        filter.addDataScheme("package");
        if (Build.VERSION.SDK_INT >= 33) {
            // These are protected broadcasts: only the system can send them.
            registerReceiver(packageReceiver, filter, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(packageReceiver, filter);
        }

        reload();
    }

    @Override
    protected void onResume() {
        super.onResume();
        nowPlaying.start(); // also picks up notification access granted while we were away
        hero.resume();
        stage.setRunning(true);
        face.setRunning(true);
        resumed = true;
        syncWave();
    }

    @Override
    protected void onPause() {
        if (movingPackage != null) endMove();
        nowPlaying.stop();
        hero.pause();
        stage.setRunning(false);
        face.setRunning(false);
        resumed = false;
        syncWave();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        unregisterReceiver(packageReceiver);
        soundWave.stop();
        loader.shutdownNow();
        imageLoader.shutdownNow();
        main.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        // Home pressed while already on the home screen: back to the top of Home.
        boolean alreadyHome = hasWindowFocus()
                && (intent.getFlags() & Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT) == 0;
        if (alreadyHome) {
            if (movingPackage != null) endMove();
            showPage(PAGE_HOME);
            focusTop();
        }
    }

    // ---- Loading and showing apps ----

    private void reload() {
        if (loader.isShutdown()) return;
        loader.execute(() -> {
            List<AppEntry> apps = repo.loadAll();
            boolean hasStore = launchIntent(PLAY_STORE) != null;
            main.post(() -> {
                if (isDestroyed()) return;
                storeButton.setVisibility(hasStore ? View.VISIBLE : View.GONE);
                if (movingPackage != null) endMove();
                repo.sort(apps);
                allApps = apps;
                showApps(true);
            });
        });
    }

    /** Rebuilds the rows and the grid; refocus keeps focus on the same app. */
    private void showApps(boolean refocus) {
        Set<String> hidden = repo.getHidden();
        List<AppEntry> visible = new ArrayList<>();
        List<AppEntry> tvApps = new ArrayList<>();
        List<AppEntry> otherApps = new ArrayList<>();
        for (AppEntry app : allApps) {
            if (hidden.contains(app.packageName)) continue;
            visible.add(app);
            if (app.leanback) tvApps.add(app);
            else otherApps.add(app);
        }
        List<RowsAdapter.Row> list = new ArrayList<>();
        if (!tvApps.isEmpty()) list.add(new RowsAdapter.Row("tv", getString(R.string.row_tv), tvApps));
        if (!otherApps.isEmpty()) list.add(new RowsAdapter.Row("other", getString(R.string.row_other), otherApps));

        String focusedPackage = focusedPackage();
        rowsAdapter.submit(list);
        appsAdapter.submit(visible);
        appsCount.setText(getResources().getQuantityString(R.plurals.app_count, visible.size(), visible.size()));
        empty.setVisibility(visible.isEmpty() ? View.VISIBLE : View.GONE);

        if (!loaded) {
            loaded = true;
            focusTop();
        } else if (refocus && focusedPackage != null) {
            focusApp(focusedPackage);
        }
    }

    /** The app whose card has focus, or null when focus is elsewhere. */
    private AppEntry focusedApp() {
        View focused = getWindow().getDecorView().findFocus();
        Object app = focused == null ? null : focused.getTag(R.id.tag_app);
        return app instanceof AppEntry ? (AppEntry) app : null;
    }

    private String focusedPackage() {
        AppEntry app = focusedApp();
        return app == null ? null : app.packageName;
    }

    // ---- Pages and focus ----

    private void showPage(int newPage) {
        if (page == newPage) return;
        if (movingPackage != null) endMove();
        page = newPage;
        boolean home = newPage == PAGE_HOME;
        tabs.setSelectedTab(home ? tabHome : tabApps);
        face.flash("wink", 900);
        rows.setVisibility(home ? View.VISIBLE : View.GONE);
        appsPage.setVisibility(home ? View.GONE : View.VISIBLE);
        hero.setVisible(home);
        syncWave();
    }

    /** Fades the hero away as the rows scroll up over it. */
    private void updateHeroFade() {
        RecyclerView.ViewHolder first = rows.findViewHolderForAdapterPosition(0);
        float top = getResources().getDimensionPixelSize(R.dimen.rows_top);
        float range = getResources().getDimensionPixelSize(R.dimen.hero_fade_range);
        float scrolled = first == null ? range : Math.max(0f, top - first.itemView.getTop());
        hero.setScrollFraction(Math.min(1f, scrolled / range));
    }

    /** Called by a tab's OK: move focus down into that page. */
    private void focusContent() {
        if (page == PAGE_HOME) rows.requestFocus();
        else appsGrid.requestFocus();
    }

    /** The top of Home: the first app. */
    private void focusTop() {
        if (rowsAdapter.getItemCount() > 0) {
            showHero(rowsAdapter.rows().get(0).apps.get(0));
            focusRowCard(0, 0);
        }
    }

    private void focusApp(String packageName) {
        if (page == PAGE_HOME) {
            int[] at = rowsAdapter.find(packageName);
            if (at != null) focusRowCard(at[0], at[1]);
        } else {
            focusGridCard(appsAdapter.indexOf(packageName));
        }
    }

    private void focusRowCard(int row, int column) {
        int rowCount = rowsAdapter.getItemCount();
        if (rowCount == 0) return;
        int r = Math.max(0, Math.min(row, rowCount - 1));
        rows.setSelectedPosition(r, holder -> {
            RowsAdapter.Holder rowHolder = (RowsAdapter.Holder) holder;
            int c = Math.max(0, Math.min(column, rowHolder.cards.getItemCount() - 1));
            rowHolder.grid.setSelectedPosition(c);
            retryFocus(() -> {
                RecyclerView.ViewHolder card = rowHolder.grid.findViewHolderForAdapterPosition(c);
                return card != null && card.itemView.requestFocus();
            }, 10);
        });
    }

    private void focusGridCard(int position) {
        int count = appsAdapter.getItemCount();
        if (count == 0) return;
        int p = Math.max(0, Math.min(position, count - 1));
        appsGrid.setSelectedPosition(p);
        retryFocus(() -> {
            RecyclerView.ViewHolder card = appsGrid.findViewHolderForAdapterPosition(p);
            return card != null && card.itemView.requestFocus();
        }, 10);
    }

    private interface Attempt {
        boolean tryNow();
    }

    /** Lists lay out after a data change; try again shortly if the view isn't there yet. */
    private void retryFocus(Attempt attempt, int attemptsLeft) {
        main.post(() -> {
            if (!attempt.tryNow() && attemptsLeft > 0) {
                main.postDelayed(() -> retryFocus(attempt, attemptsLeft - 1), 30);
            }
        });
    }

    // ---- Hero ----

    @Override
    public void onCardFocused(View card, AppEntry app, boolean focused) {
        // The row title lights up in the scene's colour while one of its cards has focus.
        for (View v = card; v != null && v.getParent() instanceof View; v = (View) v.getParent()) {
            if (v.getId() == R.id.row_root) {
                TextView title = v.findViewById(R.id.row_title);
                title.setActivated(focused);
                title.setTextColor(focused ? scene.label : getColor(R.color.off));
                if (focused) activeRowTitle = title;
                else if (activeRowTitle == title) activeRowTitle = null;
                break;
            }
        }
        if (focused && page == PAGE_HOME) {
            main.removeCallbacks(heroUpdate);
            main.postDelayed(heroUpdate, HERO_DELAY_MS);
        }
    }

    private void showHero(AppEntry app) {
        heroApp = app;
        NowPlaying.Track track = nowPlaying.track();
        if (track != null && app.packageName.equals(track.packageName)) {
            // Spotify, YouTube...: while they play, their card shows what's playing.
            heroShowsTrack = true;
            hero.showTrack(track, appIcon(track.packageName));
            updateTrackScene(track);
            syncWave();
            return;
        }
        heroShowsTrack = false;
        hero.showApp(getString(app.leanback ? R.string.kind_tv_app : R.string.kind_app), app.label);
        syncWave();

        // The app's own colour lights the stage and its light show.
        setHomeScene(Scene.of(app.colour));

        // Music apps (Spotify...) when nothing of theirs is playing: the covers of what you played last.
        List<Hero.Feature> recent = recentlyPlayed(app);
        if (!recent.isEmpty()) hero.showFeatures(recent, heroImages, getString(R.string.recently_played), app.label);
    }

    /**
     * What was played in this app, newest first, as covers that take turns in the hero. Only album
     * covers: a video's thumbnail isn't shown, so video apps keep their light show.
     */
    private List<Hero.Feature> recentlyPlayed(AppEntry app) {
        List<Hero.Feature> list = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (MediaHistory.Item item : MediaHistory.withCovers(this, app.packageName)) {
            java.io.File cover = MediaHistory.coverFile(this, item);
            if (!ImageCache.isCover(cover)) continue;
            String detail = item.subtitle != null && item.album != null ? item.subtitle + " · " + item.album
                    : item.subtitle != null ? item.subtitle : item.album;
            String when = android.text.format.DateUtils.getRelativeTimeSpanString(
                    item.time, now, android.text.format.DateUtils.MINUTE_IN_MILLIS).toString();
            // The label above says "Recently played · Spotify"; under the title, who and when.
            list.add(new Hero.Feature(item.key().hashCode(), item.title, detail, when, "file:" + cover.getPath()));
        }
        return list;
    }

    private void showTrackHero(NowPlaying.Track track) {
        heroApp = null;
        main.removeCallbacks(heroUpdate);
        heroShowsTrack = true;
        hero.showTrack(track, appIcon(track.packageName));
        updateTrackScene(track);
        syncWave();
    }

    // ---- Light ----

    @Override
    public Scene scene() {
        return scene;
    }

    /** Home's light: shown now if Home is on screen, kept for later if not. */
    private void setHomeScene(Scene newScene) {
        homeScene = newScene;
        if (page == PAGE_HOME) applyScene(newScene);
    }

    /** Lights the stage, the hero, the glass, the focused card and its row title in this scene. */
    private void applyScene(Scene newScene) {
        if (newScene.sameAs(scene)) return;
        scene = newScene;
        stage.setScene(newScene);
        hero.setScene(newScene);
        Glass.setLight(newScene);
        ((TextView) findViewById(R.id.apps_label)).setTextColor(newScene.label);
        if (activeRowTitle != null) activeRowTitle.setTextColor(newScene.label);
        View focused = getWindow().getDecorView().findFocus();
        View card = focused == null ? null : focused.findViewById(R.id.card);
        if (card != null) {
            CardAdapter.glow(focused); // the item round the card lifts and glows
            card.invalidate();
        }
    }

    /** While a song shows, its cover's primary colour lights the stage, worked out in the background. */
    private void updateTrackScene(NowPlaying.Track track) {
        if (track.art == sceneArt && sceneArt != null) return;
        if (track.art == null && sceneArt != null && track.packageName.equals(sceneApp)) {
            // A moment without a cover (the player dropped it, or sent the next song's title first): keep the
            // cover's light, unless no cover comes for a while.
            main.removeCallbacks(sceneWithoutCover);
            main.postDelayed(sceneWithoutCover, Hero.COVER_WAIT_MS);
            return;
        }
        main.removeCallbacks(sceneWithoutCover);
        sceneArt = track.art;
        sceneApp = track.packageName;
        Bitmap art = track.art;
        if (art == null || Hero.isWide(art.getWidth(), art.getHeight())) { // no cover, or a video: the app's colour
            AppEntry app = findApp(track.packageName);
            setHomeScene(app != null ? Scene.of(app.colour) : Scene.idle());
            return;
        }
        if (loader.isShutdown()) return;
        loader.execute(() -> {
            int primary = AppColors.primary(new BitmapDrawable(getResources(), art));
            main.post(() -> {
                if (!isDestroyed() && sceneArt == art && heroShowsTrack) setHomeScene(Scene.of(primary));
            });
        });
    }

    /** No cover came back: the playing app's own colour lights the stage. */
    private void lightWithoutCover() {
        NowPlaying.Track track = nowPlaying.track();
        if (isDestroyed() || !heroShowsTrack || track == null || track.art != null) return;
        sceneArt = null;
        AppEntry app = findApp(track.packageName);
        setHomeScene(app != null ? Scene.of(app.colour) : Scene.idle());
    }

    private AppEntry findApp(String packageName) {
        for (AppEntry app : allApps) {
            if (app.packageName.equals(packageName)) return app;
        }
        return null;
    }

    // ---- Sound wave ----

    /**
     * While something plays, the light show follows its sound, whichever app has focus (with Deco
     * on screen, on Home, and the visualizer on). Paused or nothing playing, it plays its patterns.
     * Since 3.02 it listens on the Apps page too, for Nova's face to nod along to the beat; the
     * light show is only on Home.
     */
    private void syncWave() {
        NowPlaying.Track track = nowPlaying.track();
        boolean listen = resumed && track != null && repo.soundWaveEnabled();
        if (listen) {
            soundWave.start();
            soundWave.setPlaying(track.playing);
        } else {
            soundWave.stop();
        }
        hero.showWave(listen && page == PAGE_HOME && track.playing);
    }

    private void showSoundWaveSetup() {
        boolean on = repo.soundWaveEnabled();
        // and what Nova makes of it (3.03), so what's happening on this TV can be told
        String beat = "";
        if (on && soundWave.status() == SoundWave.Status.FOLLOWING) {
            Beat b = soundWave.beat();
            beat = b.steady(android.os.SystemClock.uptimeMillis())
                    ? getString(R.string.beat_nodding, (int) Math.round(b.bpm()))
                    : getString(R.string.beat_listening);
        } else if (on) {
            beat = getString(R.string.beat_needs_sound);
        }
        String message = getString(R.string.sound_wave_message,
                getString(on ? statusText(soundWave.status()) : R.string.sound_wave_off), beat);
        List<String> items = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        if (on && !soundWave.hasPermission()) {
            items.add(getString(R.string.sound_wave_allow));
            actions.add(() -> requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQUEST_SOUND));
        }
        items.add(getString(on ? R.string.sound_wave_turn_off : R.string.sound_wave_turn_on));
        actions.add(() -> {
            repo.setSoundWaveEnabled(!on);
            syncWave();
        });
        items.add(getString(R.string.close));
        actions.add(() -> { });
        Sheet.pick(this, getString(R.string.sound_wave_title), message, items, which -> actions.get(which).run());
    }

    private static int statusText(SoundWave.Status status) {
        switch (status) {
            case FOLLOWING:
                return R.string.sound_wave_following;
            case NO_PERMISSION:
                return R.string.sound_wave_no_permission;
            case TV_SILENT:
                return R.string.sound_wave_tv_silent;
            case UNAVAILABLE:
                return R.string.sound_wave_unavailable;
            default:
                return R.string.sound_wave_waiting;
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode != REQUEST_SOUND) return;
        boolean granted = results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED;
        soundWave.reset(); // try listening again from scratch
        syncWave();
        showHint(granted ? R.string.sound_wave_allowed : R.string.sound_wave_denied);
    }

    // ---- Now playing ----

    private void onNowPlayingChanged() {
        NowPlaying.Track track = nowPlaying.track();
        if (track == null) {
            // Maybe just a blip: tidy up only if nothing comes back for a moment.
            if (!trackGoneSoon) {
                trackGoneSoon = true;
                main.postDelayed(trackGone, TRACK_GONE_MS);
            }
            return;
        }
        main.removeCallbacks(trackGone);
        trackGoneSoon = false;
        bindPlayer(track);
        MediaHistory.record(this, track); // for "Recently played" on the app's card later
        if (heroApp == null) {
            if (heroShowsTrack) { // mini player focused
                hero.showTrack(track, appIcon(track.packageName));
                updateTrackScene(track);
            }
        } else if (heroApp.packageName.equals(track.packageName)) {
            main.removeCallbacks(otherPlayerCheck);
            showHero(heroApp); // the player's card has focus: show its cover
        } else if (heroShowsTrack) {
            // The player's card shows its song, and another app's media is in front now: maybe only for a
            // moment. Look again shortly rather than taking the LP away and bringing it straight back.
            main.removeCallbacks(otherPlayerCheck);
            main.postDelayed(otherPlayerCheck, TRACK_GONE_MS);
        }
        syncWave(); // play and pause
    }

    private void checkOtherPlayer() {
        if (heroApp != null && heroShowsTrack) showHero(heroApp);
    }

    /** Nothing has played for a moment: hide the player and show the focused app again. */
    private void onTrackGone() {
        trackGoneSoon = false;
        if (nowPlaying.track() != null) return;
        bindPlayer(null);
        if (isInPlayer(getWindow().getDecorView().findFocus())) tabHome.requestFocus();
        if (heroShowsTrack) {
            AppEntry app = heroApp != null ? heroApp : focusedApp();
            if (app != null) showHero(app);
        }
        syncWave(); // nothing playing: no wave
    }

    /** The mini player in the top bar: cover, "title · artist", play/pause and next. */
    private void bindPlayer(NowPlaying.Track track) {
        if (track == null) {
            npBar.setVisibility(View.GONE);
            playerSong = null;
            main.removeCallbacks(playerIconInstead);
            return;
        }
        npBar.setVisibility(View.VISIBLE);
        if (playerSong == null && track.playing) face.flash("happy", 1800); // something started playing
        npTitle.setText(track.artist != null ? track.title + " · " + track.artist : track.title);
        if (track.art != null) {
            main.removeCallbacks(playerIconInstead);
            npArt.setImageBitmap(track.art);
            playerHasCover = true;
        } else if (!track.song().equals(playerSong)) {
            if (playerHasCover && track.packageName.equals(playerApp)) {
                // The next song's title came before its cover: keep the last cover a moment rather than
                // putting the app's icon in and swapping it straight out again.
                main.removeCallbacks(playerIconInstead);
                main.postDelayed(playerIconInstead, Hero.COVER_WAIT_MS);
            } else {
                npArt.setImageDrawable(appIcon(track.packageName)); // a song without a cover
                playerHasCover = false;
            }
        }
        if (!track.song().equals(playerSong)) soundWave.beat().reset(); // a new song: Nova listens for its beat afresh
        playerSong = track.song();
        playerApp = track.packageName;
        npPlay.setImageResource(track.playing ? R.drawable.ic_pause : R.drawable.ic_play);
    }

    private boolean isInPlayer(View view) {
        for (View v = view; v != null; v = v.getParent() instanceof View ? (View) v.getParent() : null) {
            if (v == npBar) return true;
        }
        return false;
    }

    private Drawable appIcon(String packageName) {
        try {
            return getPackageManager().getApplicationIcon(packageName);
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    /** Opens the player's own screen for what's playing, or else just the app. */
    private void openPlayer() {
        PendingIntent session = nowPlaying.sessionActivity();
        if (session != null) {
            try {
                if (Build.VERSION.SDK_INT >= 34) {
                    // We're on screen, so let the player come to the front.
                    ActivityOptions options = ActivityOptions.makeBasic();
                    options.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
                    session.send(this, 0, null, null, null, null, options.toBundle());
                } else {
                    session.send();
                }
                return;
            } catch (PendingIntent.CanceledException ignored) {
                // Fall back to launching the app.
            }
        }
        String packageName = nowPlaying.packageName();
        if (packageName != null) openPackage(packageName);
    }

    /** Opens an app by package name: its TV screen if it has one, else its phone one. */
    private void openPackage(String packageName) {
        Intent launch = launchIntent(packageName);
        if (launch != null) open(launch);
        else showHint(R.string.cannot_open);
    }

    private Intent launchIntent(String packageName) {
        PackageManager pm = getPackageManager();
        Intent launch = pm.getLeanbackLaunchIntentForPackage(packageName);
        return launch != null ? launch : pm.getLaunchIntentForPackage(packageName);
    }

    // ---- Cards ----

    @Override
    public void onOpen(AppEntry app) {
        open(new Intent(Intent.ACTION_MAIN)
                .addCategory(app.leanback ? Intent.CATEGORY_LEANBACK_LAUNCHER : Intent.CATEGORY_LAUNCHER)
                .setComponent(app.component)
                .addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
    }

    @Override
    public void onOptions(AppEntry app) {
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        if (page == PAGE_APPS) {
            labels.add(getString(R.string.option_move));
            actions.add(() -> startMove(app));
        }
        labels.add(getString(R.string.option_hide));
        actions.add(() -> hide(app));
        labels.add(getString(R.string.option_app_info));
        actions.add(() -> open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri(app))));
        labels.add(getString(R.string.option_uninstall));
        actions.add(() -> open(new Intent(Intent.ACTION_DELETE, packageUri(app))));
        Sheet.pick(this, app.label, null, labels, which -> actions.get(which).run());
    }

    private void hide(AppEntry app) {
        int[] at = rowsAdapter.find(app.packageName);
        int gridPosition = appsAdapter.indexOf(app.packageName);
        Set<String> hidden = repo.getHidden();
        hidden.add(app.packageName);
        repo.setHidden(hidden);
        showApps(false);
        if (page == PAGE_HOME && at != null) focusRowCard(at[0], at[1]);
        else if (page == PAGE_APPS) focusGridCard(gridPosition);
        showHint(R.string.hidden_hint);
    }

    // ---- Moving cards (Apps page) ----

    private void startMove(AppEntry app) {
        movingPackage = app.packageName;
        appsAdapter.setMoving(movingPackage);
        focusGridCard(appsAdapter.indexOf(movingPackage));
        showHint(R.string.move_hint);
    }

    private void moveBy(int delta) {
        int from = appsAdapter.indexOf(movingPackage);
        if (from < 0) {
            endMove();
            return;
        }
        int to = Math.max(0, Math.min(appsAdapter.getItemCount() - 1, from + delta));
        if (to == from) return;
        appsAdapter.move(from, to);
        focusGridCard(to);
    }

    private void endMove() {
        movingPackage = null;
        appsAdapter.setMoving(null);
        repo.saveOrder(appsAdapter.items());
        repo.sort(allApps);
        showApps(true); // the Home rows follow the new order
    }

    // ---- Launcher menu ----

    private void showLauncherOptions() {
        List<AppEntry> hiddenApps = hiddenApps();
        // The cog in the top bar: the TV's own settings first, then Deco's.
        List<String> items = new ArrayList<>();
        items.add(getString(R.string.option_tv_settings));
        items.add(getString(R.string.option_hidden_apps, hiddenApps.size()));
        items.add(getString(R.string.option_now_playing, getString(nowPlaying.hasAccess() ? R.string.on : R.string.off)));
        items.add(getString(R.string.option_sound_wave, getString(repo.soundWaveEnabled() ? R.string.on : R.string.off)));
        items.add(getString(R.string.option_home_setup));
        Sheet.pick(this, getString(R.string.settings), null, items, which -> {
            switch (which) {
                case 0:
                    open(new Intent(Settings.ACTION_SETTINGS));
                    break;
                case 1:
                    showHiddenApps(hiddenApps);
                    break;
                case 2:
                    showNowPlayingSetup();
                    break;
                case 3:
                    showSoundWaveSetup();
                    break;
                default:
                    showHomeSetup();
                    break;
            }
        });
    }

    private void showNowPlayingSetup() {
        String message = getString(R.string.now_playing_message,
                getString(nowPlaying.hasAccess() ? R.string.on : R.string.off));
        List<String> items = new ArrayList<>();
        items.add(getString(R.string.open_notification_access));
        items.add(getString(R.string.close));
        Sheet.pick(this, getString(R.string.now_playing_title), message, items, which -> {
            if (which == 0) open(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
        });
    }

    private List<AppEntry> hiddenApps() {
        Set<String> hidden = repo.getHidden();
        List<AppEntry> result = new ArrayList<>();
        for (AppEntry app : allApps) {
            if (hidden.contains(app.packageName)) result.add(app);
        }
        return result;
    }

    private void showHiddenApps(List<AppEntry> hiddenApps) {
        if (hiddenApps.isEmpty()) {
            showHint(R.string.no_hidden_apps);
            return;
        }
        List<String> labels = new ArrayList<>();
        for (AppEntry app : hiddenApps) labels.add(app.label);
        Sheet.checklist(this, getString(R.string.unhide_title), labels, getString(R.string.unhide), checked -> {
            Set<String> hidden = repo.getHidden();
            for (int i = 0; i < checked.length; i++) {
                if (checked[i]) hidden.remove(hiddenApps.get(i).packageName);
            }
            repo.setHidden(hidden);
            showApps(true);
        });
    }

    private void showHomeSetup() {
        String message = getString(R.string.home_setup_message,
                getString(isDefaultHome() ? R.string.yes : R.string.no),
                getString(isOverrideOn() ? R.string.on : R.string.off));
        List<String> items = new ArrayList<>();
        items.add(getString(R.string.open_accessibility));
        items.add(getString(R.string.close));
        Sheet.pick(this, getString(R.string.option_home_setup), message, items, which -> {
            if (which == 0) open(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        });
    }

    private boolean isDefaultHome() {
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        ResolveInfo info = getPackageManager().resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
        return info != null && info.activityInfo != null
                && getPackageName().equals(info.activityInfo.packageName);
    }

    private boolean isOverrideOn() {
        String enabled = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (enabled == null) return false;
        ComponentName service = new ComponentName(this, HomeButtonService.class);
        return enabled.contains(service.flattenToString()) || enabled.contains(service.flattenToShortString());
    }

    // ---- Remote buttons ----

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();
        boolean down = event.getAction() == KeyEvent.ACTION_DOWN;
        if (down && face != null) face.touch(); // the remote wakes the face
        if (movingPackage != null && isMoveKey(code)) {
            if (down) {
                int sideways = appsGrid.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL ? -1 : 1;
                switch (code) {
                    case KeyEvent.KEYCODE_DPAD_LEFT:
                        moveBy(-sideways);
                        break;
                    case KeyEvent.KEYCODE_DPAD_RIGHT:
                        moveBy(sideways);
                        break;
                    case KeyEvent.KEYCODE_DPAD_UP:
                        moveBy(-COLUMNS);
                        break;
                    case KeyEvent.KEYCODE_DPAD_DOWN:
                        moveBy(COLUMNS);
                        break;
                    default:
                        endMove(); // OK or Back drops the card where it is
                        break;
                }
            }
            return true;
        }
        if (code == KeyEvent.KEYCODE_BACK) {
            if (down && event.getRepeatCount() == 0) goBack();
            return true; // the home screen itself has nowhere to go back to
        }
        if (code == KeyEvent.KEYCODE_MENU) {
            View focused = getWindow().getDecorView().findFocus();
            if (focused != null && focused.getTag(R.id.tag_app) != null) {
                if (event.getAction() == KeyEvent.ACTION_UP) focused.performLongClick();
                return true;
            }
        }
        if (code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE && down && nowPlaying.track() != null) {
            nowPlaying.playPause(); // the remote's play button controls what's playing
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    /** Back, as on Apple TV: from the cards up to the tabs, then from Apps to Home. */
    private void goBack() {
        View focused = getWindow().getDecorView().findFocus();
        boolean inTabs = false;
        for (View v = focused; v != null; v = v.getParent() instanceof View ? (View) v.getParent() : null) {
            if (v == tabs) {
                inTabs = true;
                break;
            }
        }
        if (!inTabs) {
            (page == PAGE_HOME ? tabHome : tabApps).requestFocus();
        } else if (page == PAGE_APPS) {
            tabHome.requestFocus(); // its focus listener switches to Home
        }
    }

    private static boolean isMoveKey(int code) {
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_BUTTON_A:
            case KeyEvent.KEYCODE_BACK:
                return true;
            default:
                return false;
        }
    }

    // ---- Helpers ----

    private void open(Intent intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            showHint(R.string.cannot_open);
        }
    }

    private static Uri packageUri(AppEntry app) {
        return Uri.fromParts("package", app.packageName, null);
    }

    /**
     * The chrome in Nova ({@link Glass}): the tab pill and the message pill are navy glass, the current tab raised off
     * it, the remote's focus lit in ice, the remote's keys and the version small key caps of glass, and Nova's face in
     * a disc of dark glass with a crystal ring beside the mark.
     */
    private void dressChrome() {
        float d = getResources().getDisplayMetrics().density, pill = 999 * d;
        tabs.setBackground(new Glass.Card(this, pill));
        tabHome.setBackground(Glass.control(this, pill, true));
        tabApps.setBackground(Glass.control(this, pill, true));
        for (int id : new int[]{R.id.tab_store, R.id.tab_settings, R.id.np_open, R.id.np_play, R.id.np_next}) {
            findViewById(id).setBackground(Glass.control(this, pill, false));
        }
        hint.setBackground(new Glass.Card(this, pill));
        for (int id : new int[]{R.id.hero_version, R.id.hero_ok_key, R.id.hero_hold_key}) {
            findViewById(id).setBackground(Glass.dark(this, 7 * d));
        }
        android.widget.FrameLayout badge = findViewById(R.id.face_badge);
        badge.setBackground(Glass.disc(this));
        badge.setForeground(Glass.ring(this));
        face = new Face(this);
        badge.addView(face, new android.widget.FrameLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT));
    }

    /** A short message in a pill of navy glass at the bottom of the screen. */
    private void showHint(int message) {
        hint.setText(message);
        hint.animate().cancel();
        hint.animate().alpha(1f).setDuration(150).start();
        main.removeCallbacks(hideHint);
        main.postDelayed(hideHint, 3500);
    }
}
