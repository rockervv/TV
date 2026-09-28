package com.fongmi.android.tv.ui.activity;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.leanback.widget.OnChildViewHolderSelectedListener;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProvider;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.common.VideoSize;
import com.fongmi.android.tv.ui.custom.PlayerSeekView;
import androidx.media3.ui.PlayerView;

import androidx.recyclerview.widget.RecyclerView;
import androidx.viewbinding.ViewBinding;

import com.bumptech.glide.request.transition.Transition;
import com.fongmi.android.tv.App;
import com.fongmi.android.tv.Constant;
import com.fongmi.android.tv.R;
import com.fongmi.android.tv.api.config.LiveConfig;
import com.fongmi.android.tv.bean.Channel;
import com.fongmi.android.tv.bean.Config;
import com.fongmi.android.tv.bean.Epg;
import com.fongmi.android.tv.bean.EpgData;
import com.fongmi.android.tv.bean.Group;
import com.fongmi.android.tv.bean.Keep;
import com.fongmi.android.tv.bean.Live;
import com.fongmi.android.tv.bean.Result;
import com.fongmi.android.tv.databinding.ActivityLiveBinding;
import com.fongmi.android.tv.event.RefreshEvent;
import com.fongmi.android.tv.impl.Callback;
import com.fongmi.android.tv.impl.ConfigListener;
import com.fongmi.android.tv.impl.CustomTarget;
import com.fongmi.android.tv.impl.LiveListener;
import com.fongmi.android.tv.impl.PassListener;
import com.fongmi.android.tv.model.LiveViewModel;
import com.fongmi.android.tv.playback.PlaybackReset;
import com.fongmi.android.tv.playback.live.LivePlayRequest;
import com.fongmi.android.tv.playback.live.LivePlaybackController;
import com.fongmi.android.tv.playback.live.LivePlaybackHost;
import com.fongmi.android.tv.playback.live.LivePlaybackMedia;
import com.fongmi.android.tv.player.extractor.Source;
import com.fongmi.android.tv.service.PlaybackService;
import com.fongmi.android.tv.setting.LiveSetting;
import com.fongmi.android.tv.setting.PlayerSetting;
import com.fongmi.android.tv.ui.adapter.ChannelAdapter;
import com.fongmi.android.tv.ui.adapter.EpgDataAdapter;
import com.fongmi.android.tv.ui.adapter.GroupAdapter;
import com.fongmi.android.tv.ui.adapter.NavAdapter;
import com.fongmi.android.tv.ui.custom.CustomKeyDownLive;
import com.fongmi.android.tv.ui.custom.CustomLiveListView;
import com.fongmi.android.tv.ui.dialog.ChannelActionDialog;
import com.fongmi.android.tv.ui.dialog.HistoryDialog;
import com.fongmi.android.tv.ui.dialog.LiveDialog;
import com.fongmi.android.tv.ui.dialog.PassDialog;
import com.fongmi.android.tv.ui.dialog.PlayerEngineDialog;
import com.fongmi.android.tv.ui.dialog.SubTitleView;
import com.fongmi.android.tv.ui.dialog.TrackDialog;
import com.fongmi.android.tv.playback.PlaybackAction;
import com.fongmi.android.tv.utils.Clock;
import com.fongmi.android.tv.utils.ImgUtil;
import com.fongmi.android.tv.utils.KeyUtil;
import com.fongmi.android.tv.utils.Notify;
import com.fongmi.android.tv.utils.LiveUtil;
import com.fongmi.android.tv.utils.Notify;
import com.fongmi.android.tv.utils.ResUtil;
import com.fongmi.android.tv.utils.Traffic;
import com.fongmi.android.tv.utils.ViewHelper;

import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

public class LiveActivity extends PlaybackActivity implements NavAdapter.OnClickListener, GroupAdapter.OnClickListener, ChannelAdapter.OnClickListener, EpgDataAdapter.OnClickListener, CustomKeyDownLive.Listener, CustomLiveListView.Callback, TrackDialog.Listener, PassListener, ConfigListener, LiveListener, LivePlaybackHost {

    private ActivityLiveBinding mBinding;
    private ChannelAdapter mChannelAdapter;
    private EpgDataAdapter mEpgDataAdapter;
    private GroupAdapter mGroupAdapter;
    private NavAdapter mNavAdapter;
    private LivePlaybackController mLive;
    private Observer<Result> mObserveUrl;
    private CustomKeyDownLive mKeyDown;
    private LiveViewModel mViewModel;
    private Runnable mDataTimer;
    private int mDataCountdown;
    private String mPlaybackKey;
    private Channel mChannel;
    private View mOldView;
    private Group mGroup;
    private Runnable mR1;
    private Runnable mR2;
    private Runnable mR3;
    private Runnable mR4;
    private Clock mClock;
    private View mFocus2;
    private int count;
    private long mExitTime;

    public static void start(Context context) {
        context.startActivity(new Intent(context, LiveActivity.class).putExtra("empty", LiveConfig.isEmpty()));
    }

    private boolean isEmpty() {
        return getIntent().getBooleanExtra("empty", true);
    }

    private Group getKeep() {
        return mGroupAdapter.get(0);
    }

    private Live getHome() {
        return LiveConfig.get().getHome();
    }

    @Override
    protected boolean customWall() {
        return false;
    }

    @Override
    protected ViewBinding getBinding() {
        return mBinding = ActivityLiveBinding.inflate(getLayoutInflater());
    }

    @Override
    protected PlaybackService.NavigationCallback getNavigationCallback() {
        return mNavigationCallback;
    }

    @Override
    protected String getPlaybackKey() {
        return mPlaybackKey;
    }

    @Override
    protected PlayerView getPlayerView() {
        return mBinding.player;
    }

    @Override
    protected PlayerSeekView getSeekView() {
        return mBinding.control.seek;
    }

    @Override
    protected void onServiceConnected() {
        PlaybackAction.setPlaybackMode(player(), mBinding.control.action.player, mBinding.control.action.decode);
        PlaybackAction.setSpeedText(player(), mBinding.control.action.speed);
        setScale(LiveSetting.getScale());
        checkLive();
    }

    @Override
    protected void initView(Bundle savedInstanceState) {
        super.initView(savedInstanceState);
        mClock = Clock.create(mBinding.widget.clock);
        mKeyDown = CustomKeyDownLive.create(this);
        mObserveUrl = this::onUrlObserved;
        mR1 = this::hideControl;
        mR2 = this::setTraffic;
        mR3 = this::hideInfo;
        mR4 = this::hideUI;
        setRecyclerView();
        setVideoView();
        setViewModel();
    }

    @Override
    @SuppressLint("ClickableViewAccessibility")
    protected void initEvent() {
        mBinding.group.setListener(this);
        mBinding.channel.setListener(this);
        mBinding.epgData.setListener(this);
        mBinding.control.action.text.setOnClickListener(this::onTrack);
        mBinding.control.action.audio.setOnClickListener(this::onTrack);
        mBinding.control.action.video.setOnClickListener(this::onTrack);
        mBinding.control.action.speed.setUpListener(this::onSpeedAdd);
        mBinding.control.action.speed.setDownListener(this::onSpeedSub);
        mBinding.control.action.text.setUpListener(this::onSubtitleClick);
        mBinding.control.action.text.setDownListener(this::onSubtitleClick);
        mBinding.control.action.home.setOnClickListener(view -> onHome());
        mBinding.control.action.line.setOnClickListener(view -> onLine());
        mBinding.control.action.scale.setOnClickListener(view -> onScale());
        mBinding.control.action.speed.setOnClickListener(view -> onSpeed());
        mBinding.control.action.config.setOnClickListener(view -> onConfig());
        mBinding.control.action.action.setOnClickListener(view -> onAction());
        mBinding.control.action.invert.setOnClickListener(view -> onInvert());
        mBinding.control.action.across.setOnClickListener(view -> onAcross());
        mBinding.control.action.change.setOnClickListener(view -> onChange());
        mBinding.control.action.player.setOnClickListener(view -> onChoose());
        mBinding.control.action.decode.setOnClickListener(view -> onDecode());
        mBinding.video.setOnTouchListener((view, event) -> mKeyDown.onTouchEvent(event));
        mBinding.group.addOnChildViewHolderSelectedListener(new OnChildViewHolderSelectedListener() {
            @Override
            public void onChildViewHolderSelected(@NonNull RecyclerView parent, @Nullable RecyclerView.ViewHolder child, int position, int subposition) {
                if (mGroupAdapter.getItemCount() > 0) onChildSelected(child, mGroup = mGroupAdapter.get(position));
            }
        });
    }

    private void setRecyclerView() {
        mBinding.nav.setItemAnimator(null);
        mBinding.group.setItemAnimator(null);
        mBinding.channel.setItemAnimator(null);
        mBinding.epgData.setItemAnimator(null);
        mBinding.nav.setNumColumns(1);
        mBinding.channel.setNumColumns(2);
        mBinding.nav.setAdapter(mNavAdapter = new NavAdapter(this));
        mBinding.group.setAdapter(mGroupAdapter = new GroupAdapter(this));
        mBinding.channel.setAdapter(mChannelAdapter = new ChannelAdapter(this));
        mBinding.epgData.setAdapter(mEpgDataAdapter = new EpgDataAdapter(this));
        setWidth(mBinding.nav, ResUtil.dp2px(140));
        mBinding.indicator.setOnClickListener(v -> showNav());
    }

    private void setVideoView() {
        mBinding.player.setUseArtwork(false);
        setScale(LiveSetting.getScale());
        setSeekNextFocusDown(R.id.config);
        setActionFocusBoundary(mBinding.control.action.getRoot());
        PlayerEngineDialog.setText(mBinding.control.action.player);
        mBinding.control.action.invert.setSelected(LiveSetting.isInvert());
        mBinding.control.action.across.setSelected(LiveSetting.isAcross());
        mBinding.control.action.change.setSelected(LiveSetting.isChange());
    }

    private void setPlaybackMode() {
        PlaybackAction.setPlaybackMode(player(), mBinding.control.action.player, mBinding.control.action.decode);
    }

    private void setScale(int scale) {
        LiveSetting.putScale(scale);
        if (player() != null) player().setScale(scale);
        mBinding.player.setResizeMode(scale);
        mBinding.control.action.scale.setText(ResUtil.getStringArray(R.array.select_scale)[scale]);
    }

    private void setViewModel() {
        mViewModel = new ViewModelProvider(this).get(LiveViewModel.class);
        mLive = mViewModel.createPlaybackController(this);
        observeForever(mViewModel.url(), mObserveUrl);
        mViewModel.xml().observe(this, this::setEpg);
        mViewModel.epg().observe(this, this::setEpg);
        mViewModel.epgInfo().observe(this, info -> {
            mBinding.widget.title.setText(info);
            setMetadata();
        });
        mViewModel.getGroups().observe(this, items -> {
            mGroupAdapter.addAll(items);
            setPosition(LiveConfig.get().findKeepPosition(items));
            checkEmptyVirtualSource(items);
        });
        mViewModel.getGroup().observe(this, item -> {
            mGroup = item;
            mBinding.group.setSelectedPosition(mGroupAdapter.indexOf(item));
        });
        mViewModel.getChannel().observe(this, item -> {
            mChannel = item;
            setArtwork();
            showInfo();
        });
        mViewModel.live().observe(this, live -> {
            mViewModel.parseXml(live);
            setWidth(live);
        });
    }

    private void checkEmptyVirtualSource(List<Group> items) {
        if (LiveConfig.get().getHome().getType().equals("virtual")) {
            boolean isEmpty = true;
            for (Group g : items) {
                if (!g.getChannel().isEmpty()) {
                    isEmpty = false;
                    break;
                }
            }
            if (isEmpty) {
                Notify.show("「我的頻道」目前為空。請在其他倉源中長按頻道並選擇「加入我的頻道」來開始建立！");
            }
        }
    }

    private void onUrlObserved(Result result) {
        if (service() == null) return;
        boolean success = result != null && result.getMsg().isEmpty() && !result.getUrl().isEmpty();
        stopDataTimer(success);
        mLive.onUrlResult(result);
    }

    private void checkLive() {
        if (isEmpty() && !LiveConfig.get().getHome().getType().equals("virtual")) {
            LiveConfig.get().init().load(getCallback());
        } else {
            getLive();
        }
    }

    private Callback getCallback() {
        return new Callback() {
            @Override
            public void success() {
                getLive();
            }

            @Override
            public void error(String msg) {
                Notify.show(msg);
            }
        };
    }

    private void getLive() {
        android.util.Log.d("LiveDebug", ">>> [getLive] Loading Home: " + getHome().getName());
        mBinding.control.action.home.setText(LiveConfig.isOnly() ? getString(R.string.live_refresh) : getHome().getName());
        mViewModel.parse(getHome());
        showProgress();
    }

    private void setWidth(Live live) {
        setWidth(mBinding.group, ViewHelper.getWidth(live, ResUtil.dp2px(72), 16));
    }

    @Override
    public void setWidth(Group group) {
        setWidth(mBinding.channel, ViewHelper.getWidth(group, ResUtil.dp2px(60), ResUtil.dp2px(240), 16));
    }

    private void setWidth(Epg epg) {
        setWidth(mBinding.epgData, ViewHelper.getWidth(epg, ResUtil.dp2px(52), 16));
    }

    private void setWidth(View view, int width) {
        view.post(() -> ViewHelper.setWidth(view, width));
    }

    private void setPosition(int[] position) {
        if (position[0] == -1) return;
        int size = mGroupAdapter.getItemCount();
        if (size == 1 || position[0] >= size) return;
        mGroup = mGroupAdapter.get(position[0]);
        mBinding.group.setSelectedPosition(position[0]);
        mGroup.setPosition(position[1]);
        mLive.selectGroup(mGroup);
        mLive.selectChannel(mGroup.current());
    }

    private void setPosition() {
        if (mChannel == null) return;
        mGroup = mChannel.getGroup();
        int position = mGroupAdapter.indexOf(mGroup);
        boolean change = mBinding.group.getSelectedPosition() != position;
        if (change) mBinding.group.setSelectedPosition(position);
        if (change) mChannelAdapter.addAll(mGroup.getChannel());
        mBinding.channel.setSelectedPosition(mGroup.getPosition());
    }

    private void onChildSelected(@Nullable RecyclerView.ViewHolder child, Group group) {
        if (mOldView != null) mOldView.setSelected(false);
        if ((mOldView = child != null ? child.itemView : null) == null) return;
        mOldView.setSelected(true);
        onItemClick(group);
        resetPass();
    }

    private void setSelected(EpgData item) {
        mEpgDataAdapter.setSelected(item);
        notifyItemChanged(mBinding.epgData, mEpgDataAdapter);
    }

    private void checkPlay() {
        if (player().isPlaying()) onPaused();
        else onPlay();
    }

    private void onTrack(View view) {
        TrackDialog.create().type(Integer.parseInt(view.getTag().toString())).player(player()).show(this);
        hideControl();
    }

    private void onHome() {
        if (LiveConfig.isOnly()) setLive(getHome());
        else LiveDialog.create().show(this);
        hideControl();
    }

    private void onLine() {
        nextLine(false);
    }

    private void onScale() {
        int index = LiveSetting.getScale();
        String[] array = ResUtil.getStringArray(R.array.select_scale);
        setScale(index == array.length - 1 ? 0 : ++index);
    }

    private void onSpeed() {
        PlaybackAction.addSpeed(player(), mBinding.control.action.speed);
    }

    private void onSpeedAdd() {
        PlaybackAction.addSpeed(player(), mBinding.control.action.speed, 0.25f);
    }

    private void onSpeedSub() {
        PlaybackAction.subSpeed(player(), mBinding.control.action.speed, 0.25f);
    }

    private void onConfig() {
        HistoryDialog.create().live().readOnly().show(this);
        hideControl();
    }

    private void onAction() {
        checkPlay();
    }

    private void onInvert() {
        LiveSetting.putInvert(!LiveSetting.isInvert());
        mBinding.control.action.invert.setSelected(LiveSetting.isInvert());
    }

    private void onAcross() {
        LiveSetting.putAcross(!LiveSetting.isAcross());
        mBinding.control.action.across.setSelected(LiveSetting.isAcross());
    }

    private void onChange() {
        LiveSetting.putChange(!LiveSetting.isChange());
        mBinding.control.action.change.setSelected(LiveSetting.isChange());
    }

    private void onChoose() {
        PlayerEngineDialog.show(this, mBinding.control.action.player, player(), mBinding.widget.title.getText());
        hideControl();
    }

    private void onDecode() {
        PlaybackAction.toggleDecode(player());
    }

    private void hideUI() {
        App.removeCallbacks(mR4);
        mBinding.nav.setVisibility(View.GONE);
        mBinding.indicator.setVisibility(View.GONE);
        if (isGone(mBinding.recycler)) return;
        mBinding.recycler.setVisibility(View.GONE);
        setPosition();
    }

    private void showUI() {
        if (isVisible(mBinding.recycler) || mGroupAdapter.getItemCount() == 0) return;
        mBinding.recycler.setVisibility(View.VISIBLE);
        mBinding.indicator.setVisibility(View.VISIBLE);
        mBinding.indicator.setAlpha(0.3f);
        setPosition();
        setUITimer();
        hideEpg();
    }

    private final PlaybackService.NavigationCallback mNavigationCallback = new PlaybackService.NavigationCallback() {
        @Override
        public void onNext() {
            mLive.nextChannel();
        }

        @Override
        public void onPrev() {
            mLive.prevChannel();
        }

        @Override
        public void onStop() {
            if (isStop()) finish();
        }
    };

    @Override
    protected void onPrepare() {
        mBinding.widget.status.setVisibility(View.VISIBLE);
        mBinding.widget.status.setText(R.string.play_status_data_success);
        mBinding.widget.status.postDelayed(() -> mBinding.widget.status.setText(R.string.play_status_preparing), 1000);
        setPlaybackMode();
    }

    @Override
    public void onIsPlayingChanged(boolean isPlaying) {
        if (isPlaying) hideProgress();
        super.onIsPlayingChanged(isPlaying);
    }

    @Override
    protected void onDecodeChanged() {
        setPlaybackMode();
    }

    @Override
    protected void onTracksChanged() {
        setTrackVisible();
    }

    @Override
    protected void onError(String msg) {
        mLive.playbackError(msg);
    }

    @Override
    protected void onReclaim() {
        mLive.reclaim(player().getPosition());
    }

    @Override
    protected void onStateChanged(int state) {
        switch (state) {
            case Player.STATE_BUFFERING:
                showProgress();
                mBinding.widget.status.setVisibility(View.VISIBLE);
                mBinding.widget.status.setText(R.string.play_status_preparing);
                break;
            case Player.STATE_READY:
                hideProgress();
                mBinding.widget.status.setVisibility(View.GONE);
                player().reset();
                break;
            case Player.STATE_ENDED:
                mLive.playbackEnded();
                break;
        }
    }

    @Override
    public void onTimeoutCountdown(long ms) {
        if (ms > 0) {
            mBinding.widget.status.setVisibility(View.VISIBLE);
            mBinding.widget.status.setText(ResUtil.getString(R.string.play_status_reading, ms / 1000.0f));
        } else if (ms == 0) {
            mBinding.widget.status.setVisibility(View.VISIBLE);
            mBinding.widget.status.setText(R.string.play_status_data_timeout);
        } else {
            mBinding.widget.status.setVisibility(View.GONE);
        }
    }

    @Override
    protected void onPlayingChanged(boolean isPlaying) {
        if (isPlaying) {
            mBinding.control.action.action.setText(R.string.pause);
        } else if (isPaused()) {
            mBinding.control.action.action.setText(R.string.play);
        }
    }

    @Override
    protected void onSizeChanged(VideoSize size) {
        android.util.Log.d("LiveActivity", ">>> [Surface Size] " + size.width + "x" + size.height);
        mBinding.widget.size.setText(player().getSizeText());
    }

    @Override
    public void showEpg(Channel item) {
        if (mChannel == null || mChannel.getData(mViewModel.getZoneId()).getList().isEmpty() || mEpgDataAdapter.getItemCount() == 0 || !mChannel.equals(item) || !mChannel.getGroup().equals(mGroup)) return;
        mBinding.epgData.setSelectedPosition(mChannel.getData(mViewModel.getZoneId()).getSelected());
        mBinding.epgData.setVisibility(View.VISIBLE);
        mBinding.channel.setVisibility(View.GONE);
        mBinding.group.setVisibility(View.GONE);
        mBinding.epgData.requestFocus();
    }

    @Override
    public void hideEpg() {
        mBinding.channel.setVisibility(View.VISIBLE);
        mBinding.group.setVisibility(View.VISIBLE);
        mBinding.epgData.setVisibility(View.GONE);
        mBinding.channel.requestFocus();
    }

    @Override
    public void showProgress() {
        mBinding.progress.getRoot().setVisibility(View.VISIBLE);
        App.post(mR2, 0);
        hideCenter();
        hideError();
    }

    private void hideProgress() {
        mBinding.progress.getRoot().setVisibility(View.GONE);
        mBinding.widget.status.setVisibility(View.GONE);
        App.removeCallbacks(mR2);
        Traffic.reset();
    }

    private void showError(String text) {
        mBinding.widget.error.setVisibility(View.VISIBLE);
        mBinding.widget.text.setText(text);
        hideProgress();
        showInfo();
    }

    private void hideError() {
        mBinding.widget.error.setVisibility(View.GONE);
        mBinding.widget.text.setText("");
    }

    private void showControl(View view) {
        mBinding.control.getRoot().setVisibility(View.VISIBLE);
        mBinding.widget.top.setVisibility(View.VISIBLE);
        mBinding.control.getRoot().setElevation(24f);
        mBinding.control.getRoot().setZ(100f);
        mBinding.widget.top.setElevation(24f);
        mBinding.widget.top.setZ(100f);
        mBinding.control.getRoot().bringToFront();
        mBinding.widget.top.bringToFront();
        mBinding.control.getRoot().requestLayout();
        mBinding.widget.top.requestLayout();
        App.post(view::requestFocus, 25);
        setR1Callback();
        hideInfo();
    }

    private void hideControl() {
        mBinding.control.getRoot().setVisibility(View.GONE);
        mBinding.widget.top.setVisibility(View.GONE);
        App.removeCallbacks(mR1);
    }

    private void hideCenter() {
        mBinding.widget.action.setImageResource(R.drawable.ic_widget_play);
        mBinding.widget.center.setVisibility(View.GONE);
    }

    private void showInfo() {
        if (mChannel == null) return;
        mBinding.widget.bottom.setVisibility(View.VISIBLE);
        mBinding.widget.bottom.setElevation(24f);
        mBinding.widget.bottom.setZ(100f);
        mBinding.widget.bottom.bringToFront();
        mBinding.widget.bottom.requestLayout();
        setR3Callback();
        setInfo();
    }

    private void hideInfo() {
        mBinding.widget.bottom.setVisibility(View.GONE);
        App.removeCallbacks(mR3);
    }

    private void setTraffic() {
        Traffic.setSpeed(mBinding.progress.traffic);
        App.post(mR2, 1000);
    }

    private void setR1Callback() {
        App.post(mR1, Constant.INTERVAL_HIDE);
    }

    private void setR3Callback() {
        App.post(mR3, Constant.INTERVAL_HIDE);
    }

    private void onToggle() {
        if (isVisible(mBinding.control.getRoot())) hideControl();
        else if (isVisible(mBinding.recycler)) hideUI();
        else showUI();
        hideInfo();
    }

    private void resetPass() {
        this.count = 0;
    }

    private void setArtwork() {
        ImgUtil.load(this, mChannel.getLogo(), new CustomTarget<>() {
            @Override
            public void onResourceReady(@NonNull Drawable resource, @Nullable Transition<? super Drawable> transition) {
                mBinding.player.setDefaultArtwork(resource);
            }

            @Override
            public void onLoadFailed(@Nullable Drawable errorDrawable) {
                mBinding.player.setDefaultArtwork(errorDrawable);
            }
        });
    }

    @Override
    public void onItemClick(int resId) {
        android.util.Log.d("LiveActivity", "onItemClick (Nav) | resId: " + ResUtil.getString(resId));
        if (resId == R.string.nav_source) {
            LiveDialog.create().show(this);
        } else if (resId == R.string.nav_manage) {
            setLive(LiveUtil.getMyLive());
            hideNav();
            Notify.show("已切換至我的頻道管理模式");
        } else if (resId == R.string.nav_setting) {
            SettingActivity.start(this);
        } else if (resId == R.string.nav_quit) {
            if (isTaskRoot()) startActivity(new Intent(this, HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
            finish();
        }
    }

    @Override
    public void onItemClick(Group item) {
        mLive.selectGroup(item);
        if (!item.isKeep() || ++count < 5 || mViewModel.getHides().isEmpty()) return;
        PassDialog.create().show(this);
        App.removeCallbacks(mR4);
        resetPass();
    }

    @Override
    public void onItemClick(Channel item) {
        if (!item.getData(mViewModel.getZoneId()).getList().isEmpty() && item.isSelected() && mChannel != null && mChannel.equals(item) && mChannel.getGroup().equals(mGroup)) {
            showEpg(item);
        } else if (mGroup != null) {
            mGroup.setPosition(mBinding.channel.getSelectedPosition());
            mLive.selectChannel(item.group(mGroup));
            hideUI();
        }
    }

    @Override
    public boolean onLongClick(Channel item) {
        android.util.Log.d("LiveActivity", "onLongClick | channel: " + item.getName());
        if (mGroup.isHidden()) return false;
        ChannelActionDialog.create().channel(item).show(this);
        return true;
    }

    @Override
    public void onItemClick(EpgData item) {
        mLive.selectEpg(item, player().getPosition());
    }

    private void addKeep(Channel item) {
        getKeep().add(item);
        Keep keep = new Keep();
        keep.setKey(item.getName());
        keep.setType(1);
        keep.save();
    }

    private void delKeep(Channel item) {
        if (mGroup.isKeep()) mChannelAdapter.remove(item);
        if (mChannelAdapter.getItemCount() == 0) mBinding.group.requestFocus();
        getKeep().getChannel().remove(item);
        Keep.delete(item.getName());
    }

    private void setInfo() {
        if (mChannel == null) return;
        mViewModel.getEpg(mChannel);
        mBinding.widget.play.setText("");
        mBinding.widget.name.setMaxEms(48);
        mChannel.loadLogo(mBinding.widget.logo);
        mBinding.widget.title.setSelected(true);
        mBinding.widget.line.setText(mChannel.getLine());
        mBinding.widget.name.setText(mChannel.getShow());
        mBinding.widget.title.setText(mChannel.getShow());
        mBinding.control.action.line.setText(mChannel.getLine());
        mBinding.widget.number.setText(mChannel.getNumber());
        mBinding.widget.line.setVisibility(mChannel.getLineVisible());
        mBinding.control.action.line.setVisibility(mChannel.getLineVisible());
    }

    private void setEpg(Epg epg) {
        if (mChannel == null || !mChannel.getTvgId().equals(epg.getKey())) return;
        EpgData data = epg.getEpgData();
        boolean hasTitle = !data.getTitle().isEmpty();
        mEpgDataAdapter.addAll(epg.getList());
        mBinding.widget.name.setMaxEms(hasTitle ? 12 : 48);
        mBinding.widget.play.setText(data.format());
        setWidth(epg);
    }

    private void setEpg(boolean success) {
        if (mChannel != null && success) mViewModel.getEpg(mChannel);
    }

    private void start(Result result, long startPositionMs) {
        mPlaybackKey = result.getRealUrl();
        if (player() != null) player().setLive(true);
        startPlayer(mPlaybackKey, result, false, getHome().getTimeout(), startPositionMs, buildMetadata());
    }

    private void stopPlayer() {
        player().clear();
        player().stop();
    }

    @Override
    public boolean isPlayerLive() {
        return player().isLive();
    }

    @Override
    public ZoneId getZoneId() {
        return mViewModel.getZoneId();
    }

    @Override
    public void requestUrl(LivePlayRequest request) {
        mViewModel.getUrl(request.getChannel(), request.getPosition());
        startDataTimer();
    }

    @Override
    public void requestCatchupUrl(LivePlayRequest request) {
        mViewModel.getUrl(request.getChannel(), request.getCatchupData(), request.getPosition());
        startDataTimer();
        hideUI();
    }

    private void startDataTimer() {
        App.removeCallbacks(mDataTimer);
        mDataCountdown = 300;
        mDataTimer = new Runnable() {
            @Override
            public void run() {
                if (mDataCountdown <= 0) {
                    mBinding.widget.status.setText(R.string.play_status_data_timeout);
                    mLive.playbackError(getString(R.string.play_status_data_timeout));
                } else {
                    mBinding.widget.status.setVisibility(View.VISIBLE);
                    mBinding.widget.status.setText(ResUtil.getString(R.string.play_status_reading, mDataCountdown / 10.0f));
                    mDataCountdown--;
                    App.post(this, 100);
                }
            }
        };
        App.post(mDataTimer, 0);
    }

    private void stopDataTimer(boolean success) {
        App.removeCallbacks(mDataTimer);
        if (success) {
            mBinding.widget.status.setVisibility(View.VISIBLE);
            mBinding.widget.status.setText(R.string.play_status_data_success);
        }
    }

    @Override
    public void stopPlaybackForRefresh() {
        stopPlayer();
    }

    @Override
    public void startPlayback(Result result, long position, Channel channel) {
        start(result, position);
    }

    @Override
    public void resetPlaybackForError(String msg) {
        PlaybackReset.afterError(player());
        showError(msg);
    }

    @Override
    public void renderGroupSelection(Group group) {
    }

    @Override
    public void renderGroupChannels(Group group) {
        setWidth(group);
        mChannelAdapter.addAll(group.getChannel());
        mBinding.channel.setSelectedPosition(Math.max(group.getPosition(), 0));
    }

    @Override
    public void renderChannelSelection(Channel channel) {
        mChannel = channel;
        showInfo();
    }

    @Override
    public void renderLineSelection(Channel channel, boolean show) {
        mChannel = channel;
        if (show) showInfo();
        else setInfo();
    }

    @Override
    public void renderEpgSelection(Channel channel, EpgData data) {
        setSelected(data);
    }

    @Override
    public void showCatchupReady(Channel channel, EpgData data) {
        mBinding.widget.title.setText(getString(R.string.detail_title, channel.getShow(), data.getTitle()));
        Notify.show(getString(R.string.play_ready, data.getTitle()));
    }

    private void resetAdapter() {
        mBinding.control.action.line.setVisibility(View.GONE);
        mBinding.widget.title.setText("");
        mEpgDataAdapter.clear();
        mChannelAdapter.clear();
        mGroupAdapter.clear();
        mChannel = null;
        mGroup = null;
    }

    @Override
    public void onSubtitleClick() {
        SubTitleView.create().view(mBinding.player.getSubtitleView()).player(player()).show(this);
        App.post(this::hideControl, 100);
    }

    @Override
    public void setConfig(Config config) {
        Config current = LiveConfig.get().getConfig();
        LiveConfig.load(config, getCallback(current));
    }

    private Callback getCallback(Config config) {
        return new Callback() {
            @Override
            public void start() {
                showProgress();
            }

            @Override
            public void success() {
                setLive(getHome());
            }

            @Override
            public void error(String msg) {
                LiveConfig.load(config, new Callback());
                Notify.show(msg);
                hideProgress();
            }
        };
    }

    @Override
    public void setLive(Live item) {
        if (item.isSelected()) item.getGroups().clear();
        LiveConfig.get().setHome(item);
        player().reset();
        player().clear();
        player().stop();
        resetAdapter();
        hideControl();
        mLive.reset();
        getLive();
    }

    @Override
    public void setPass(String pass) {
        mViewModel.setPass(pass);
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onRefreshEvent(RefreshEvent event) {
        switch (event.getType()) {
            case LIVE -> setLive(getHome());
            case PLAYER -> mLive.refresh(player().getPosition());
        }
    }

    private void setTrackVisible() {
        PlaybackAction.setTracks(player(), mBinding.control.action.text, mBinding.control.action.audio, mBinding.control.action.video, mBinding.control.action.speed);
    }

    private MediaMetadata buildMetadata() {
        return LivePlaybackMedia.metadata(mChannel, mBinding.widget.play.getText());
    }

    private void setMetadata() {
        player().setMetadata(buildMetadata());
    }

    private void prevChannel() {
        mLive.prevChannel();
    }

    private void nextChannel() {
        mLive.nextChannel();
    }

    private void prevLine() {
        mLive.prevLine();
    }

    private void nextLine(boolean show) {
        mLive.nextLine(show);
    }

    private void seek(long time) {
        mKeyDown.reset();
        seekTo(time);
    }

    private void onPaused() {
        controller().pause();
    }

    private void onPlay() {
        controller().play();
    }

    private View getFocus2() {
        return mFocus2 == null || mFocus2.getVisibility() != View.VISIBLE ? mBinding.control.action.config : mFocus2;
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (isVisible(mBinding.control.getRoot())) setR1Callback();
        if (isVisible(mBinding.control.getRoot())) mFocus2 = getCurrentFocus();
        if (KeyUtil.isLeftKey(event) && event.getAction() == KeyEvent.ACTION_DOWN && mBinding.group.hasFocus()) {
            mBinding.indicator.requestFocus();
            return true;
        }
        if (KeyUtil.isRightKey(event) && event.getAction() == KeyEvent.ACTION_DOWN && mBinding.indicator.hasFocus()) {
            mBinding.group.requestFocus();
            return true;
        }
        if (KeyUtil.isLeftKey(event) && event.getAction() == KeyEvent.ACTION_DOWN && mBinding.indicator.hasFocus()) {
            showNav();
            return true;
        }
        if (KeyUtil.isRightKey(event) && event.getAction() == KeyEvent.ACTION_DOWN && mBinding.nav.hasFocus()) {
            hideNav();
            return true;
        }
        if (mKeyDown.hasEvent(event) && service() != null && mKeyDown.onKeyDown(event)) return true;
        return super.dispatchKeyEvent(event);
    }

    private void showNav() {
        if (isVisible(mBinding.nav)) return;
        mBinding.nav.setVisibility(View.VISIBLE);
        mBinding.indicator.setVisibility(View.GONE);
        setWidth(mBinding.nav, ResUtil.dp2px(220));
        mBinding.nav.requestFocus();
    }

    private void hideNav() {
        if (isGone(mBinding.nav)) return;
        mBinding.nav.setVisibility(View.GONE);
        mBinding.indicator.setVisibility(View.VISIBLE);
        mBinding.group.requestFocus();
    }

    @Override
    public void setUITimer() {
        if (isVisible(mBinding.recycler)) return;
        App.post(mR4, Constant.INTERVAL_HIDE);
    }

    @Override
    public boolean dispatch(boolean check) {
        return !check || isGone(mBinding.recycler) && isGone(mBinding.control.getRoot());
    }

    @Override
    public void onShow(String number) {
        mBinding.widget.digital.setText(number);
        mBinding.widget.digital.setVisibility(View.VISIBLE);
    }

    @Override
    public void onFind(String number) {
        mBinding.widget.digital.setVisibility(View.GONE);
        setPosition(LiveConfig.get().findByChannelNumber(number, mGroupAdapter.unmodifiableList()));
    }

    @Override
    public void onSeeking(long time) {
        if (player().isLive()) return;
        mBinding.widget.center.setVisibility(View.VISIBLE);
        mBinding.widget.duration.setText(player().getDurationTime());
        mBinding.widget.position.setText(player().getPositionTime(time));
        mBinding.widget.action.setImageResource(time > 0 ? R.drawable.ic_widget_forward : R.drawable.ic_widget_rewind);
        hideProgress();
    }

    @Override
    public void onKeyUp() {
        if (LiveSetting.isInvert()) nextChannel();
        else prevChannel();
    }

    @Override
    public void onKeyDown() {
        if (LiveSetting.isInvert()) prevChannel();
        else nextChannel();
    }

    @Override
    public void onKeyLeft(long time) {
        if (player().isLive()) {
            if (isGone(mBinding.recycler)) {
                showUI();
                mBinding.indicator.setVisibility(View.VISIBLE);
                mBinding.group.requestFocus();
            } else {
                prevLine();
            }
        } else {
            seek(time);
        }
    }

    @Override
    public void onKeyRight(long time) {
        if (player().isLive()) nextLine(true);
        else seek(time);
    }

    @Override
    public void onKeyCenter() {
        hideInfo();
        showUI();
    }

    @Override
    public void onMenu() {
        showControl(getFocus2());
    }

    @Override
    public void onSingleTap() {
        onToggle();
    }

    @Override
    public void onDoubleTap() {
        if (isVisible(mBinding.recycler)) hideUI();
        else if (isVisible(mBinding.control.getRoot())) hideControl();
        else onMenu();
    }

    @Override
    protected void onStart() {
        super.onStart();
        mClock.stop().start();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (PlayerSetting.isBackgroundOff()) mClock.stop();
    }

    @Override
    protected boolean handleBack() {
        return true;
    }

    @Override
    protected void onBackPress() {
        if (isVisible(mBinding.nav)) {
            hideNav();
        } else if (isGone(mBinding.recycler) && mGroupAdapter.getItemCount() > 0) {
            if (isVisible(mBinding.control.getRoot())) hideControl();
            if (isVisible(mBinding.widget.bottom)) hideInfo();
            showUI();
        } else if (System.currentTimeMillis() - mExitTime < 2000) {
            if (isTaskRoot()) startActivity(new Intent(this, HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
            finish();
        } else {
            mExitTime = System.currentTimeMillis();
            Notify.show(R.string.app_exit);
        }
    }

    @Override
    protected void onDestroy() {
        mClock.release();
        Source.get().exit();
        App.removeCallbacks(mR1, mR2, mR3, mR4, mDataTimer);
        super.onDestroy();
    }
}
