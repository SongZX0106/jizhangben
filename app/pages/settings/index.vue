<template>
  <view class="page">
    <view class="main">
      <view class="settings-header">
        <text class="settings-title">设置</text>
        <text class="settings-subtitle">Settings</text>
      </view>

      <view class="menu-card">
        <view class="menu-item" @click="openRecognition">
          <view class="menu-info">
            <text class="menu-name">金额识别设置</text>
            <text class="menu-desc">配置 OCR 和百炼 API Key</text>
          </view>
          <view class="menu-right">
            <text :class="['menu-status', configured ? 'ok' : '']">{{
              configured ? "已配置" : "未配置"
            }}</text>
            <text class="menu-arrow">›</text>
          </view>
        </view>
      </view>

      <view class="card version-card">
        <view class="row">
          <view>
            <text class="label version-label">当前版本</text>
            <text class="hint">v{{ appVersion }}</text>
          </view>
          <button class="check-update" @click="manualCheckUpdate">检查更新</button>
        </view>
      </view>
    </view>
    <BottomNav active="settings" />
    <UpdateModal />
  </view>
</template>

<script setup>
import { ref } from "vue";
import { onShow } from "@dcloudio/uni-app";
import BottomNav from "../../components/BottomNav.vue";
import UpdateModal from "../../components/UpdateModal.vue";
import { getSettings, isConfigured } from "../../utils/recognitionSettings.js";
import { checkAppUpdate, getAppVersion } from "../../utils/update.js";

const configured = ref(false);
const appVersion = getAppVersion();

function loadStatus() {
  try {
    configured.value = isConfigured(getSettings());
  } catch {
    configured.value = false;
    uni.showToast({ title: "读取设置失败，请重新配置", icon: "none" });
  }
}

onShow(loadStatus);

function openRecognition() {
  uni.navigateTo({ url: "/pages/settings/recognition" });
}

function manualCheckUpdate() {
  checkAppUpdate({ silent: false });
}
</script>

<style scoped>
.page {
  background: #f5f2ed;
  min-height: 100vh;
  color: #1a1a1a;
}
.main {
  max-width: 640px;
  margin: 0 auto;
  padding: 16px 20px 110px;
  padding-top: calc(var(--status-bar-height) + 24px);
  padding-bottom: calc(110px + env(safe-area-inset-bottom));
}
.settings-header {
  display: flex;
  align-items: baseline;
  margin-bottom: 18px;
}
.settings-title {
  font-family: "Noto Serif SC", serif;
  font-size: 30px;
  font-weight: 900;
  letter-spacing: 4px;
}
.settings-subtitle {
  font-family: "Playfair Display", serif;
  margin-left: 12px;
  font-size: 11px;
  color: #867f77;
  letter-spacing: 3px;
  text-transform: uppercase;
}
.menu-card {
  background: #fffdf9;
  border: 1px solid rgba(26, 26, 26, 0.08);
  border-radius: 12px;
  overflow: hidden;
}
.menu-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px;
}
.menu-info {
  flex: 1;
  min-width: 0;
}
.menu-name {
  display: block;
  font-size: 15px;
  font-weight: 600;
}
.menu-desc {
  display: block;
  margin-top: 4px;
  font-size: 12px;
  color: #6b625c;
}
.menu-right {
  display: flex;
  align-items: center;
  margin-left: 12px;
}
.menu-status {
  font-size: 12px;
  color: #a74a30;
}
.menu-status.ok {
  color: #296940;
}
.menu-arrow {
  margin-left: 6px;
  font-size: 18px;
  color: #a0a0a0;
}
.card {
  padding: 16px;
  border-radius: 12px;
  background: #fffdf9;
  border: 1px solid rgba(26, 26, 26, 0.08);
}
.label {
  display: block;
  font-weight: 600;
  font-size: 13px;
}
.hint {
  display: block;
  margin-top: 6px;
  font-size: 13px;
  line-height: 1.65;
  color: #6b625c;
}
.row {
  font-size: 14px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: space-between;
}
button::after { border: 0; }
.version-card { margin-top: 24px; }
.version-label { margin-top: 0; }
.check-update {
  margin: 0;
  padding: 0 14px;
  height: 34px;
  line-height: 34px;
  background: #f5f2ed;
  color: #1a1a1a;
  font-size: 13px;
  border-radius: 8px;
}
</style>
