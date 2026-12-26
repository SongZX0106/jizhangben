<template>
  <view class="update-overlay" v-if="visible" @click="close">
    <view class="update-card" @click.stop>
      <view class="update-badge">
        <text class="update-badge-text">NEW</text>
      </view>
      <text class="update-title">发现新版本</text>
      <text class="update-version">v{{ version }}</text>
      <text class="update-current">当前版本 v{{ currentVersion }}</text>
      <view class="update-changelog">
        <text class="update-changelog-label">更新内容</text>
        <text class="update-changelog-text">{{ changelog }}</text>
      </view>
      <view class="update-actions">
        <view class="update-btn update-later" @click="close">
          <text>以后再说</text>
        </view>
        <view class="update-btn update-now" @click="confirm">
          <text>立即更新</text>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { onMounted, onUnmounted, ref } from "vue";
import { consumePendingUpdate, getAppVersion, openDownloadUrl } from "../utils/update.js";

const visible = ref(false);
const version = ref("");
const currentVersion = ref("");
const changelog = ref("");
const downloadUrl = ref("");

function show(info) {
  if (!info) return;
  version.value = info.version || "";
  currentVersion.value = getAppVersion();
  changelog.value = info.changelog || "发现新版本，建议立即更新。";
  downloadUrl.value = info.download_url || "";
  visible.value = true;
}

function close() {
  visible.value = false;
}

function confirm() {
  visible.value = false;
  openDownloadUrl(downloadUrl.value);
}

function onUpdateAvailable(info) {
  consumePendingUpdate();
  show(info);
}

onMounted(() => {
  uni.$on("app-update-available", onUpdateAvailable);
  show(consumePendingUpdate());
});

onUnmounted(() => {
  uni.$off("app-update-available", onUpdateAvailable);
});
</script>

<style scoped>
.update-overlay {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 999;
  background: rgba(26, 26, 26, 0.42);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 0 28px;
}
.update-card {
  width: 100%;
  max-width: 320px;
  background: #fffdf9;
  border-radius: 22px;
  padding: 28px 22px 20px;
  display: flex;
  flex-direction: column;
  align-items: center;
  box-shadow: 0 18px 48px rgba(26, 26, 26, 0.16);
}
.update-badge {
  min-width: 52px;
  height: 24px;
  padding: 0 10px;
  border-radius: 999px;
  background: rgba(196, 93, 62, 0.12);
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 14px;
}
.update-badge-text {
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 1.5px;
  color: #c45d3e;
}
.update-title {
  font-family: "Noto Serif SC", serif;
  font-size: 20px;
  font-weight: 700;
  color: #1a1a1a;
}
.update-version {
  margin-top: 8px;
  font-family: "JetBrains Mono", monospace;
  font-size: 22px;
  font-weight: 700;
  color: #c45d3e;
}
.update-current {
  margin-top: 4px;
  font-size: 12px;
  color: #a0a0a0;
}
.update-changelog {
  width: 100%;
  margin-top: 18px;
  padding: 14px 14px 12px;
  border-radius: 14px;
  background: #f5f2ed;
}
.update-changelog-label {
  display: block;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 1px;
  color: #8a8178;
  margin-bottom: 6px;
}
.update-changelog-text {
  display: block;
  font-size: 13px;
  line-height: 1.7;
  color: #5f5a54;
}
.update-actions {
  width: 100%;
  display: flex;
  gap: 10px;
  margin-top: 20px;
}
.update-btn {
  flex: 1;
  height: 44px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
}
.update-btn text {
  font-size: 14px;
  font-weight: 600;
}
.update-later {
  background: #f5f2ed;
}
.update-later text {
  color: #6b6b6b;
}
.update-now {
  background: #1a1a1a;
}
.update-now text {
  color: #fffdf9;
}
</style>
