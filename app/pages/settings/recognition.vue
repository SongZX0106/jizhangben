<template>
  <view class="page">
    <view class="main">
      <view class="detail-header">
        <text class="detail-back" @click="goBack">返回</text>
        <text class="detail-title">金额识别设置</text>
        <text class="detail-placeholder"></text>
      </view>

      <text class="intro">识别时，手机会把截图发给百度 OCR，再把识别出的文字发给阿里云百炼。两项服务可能计费，请先遮挡卡号等敏感信息。</text>

      <text class="section-title">百度智能云 · 通用文字识别（标准版）</text>
      <view class="card">
        <text class="label">API Key</text>
        <input v-model="form.baiduApiKey" password :maxlength="-1" placeholder="输入百度 API Key" />
        <text class="apply-link" @click="openApplyUrl(BAIDU_OCR_URL)">去百度智能云申请</text>
        <text class="label">Secret Key</text>
        <input v-model="form.baiduSecretKey" password :maxlength="-1" placeholder="输入同一应用的 Secret Key" />
      </view>

      <text class="section-title">阿里云百炼 · 北京地域</text>
      <view class="card">
        <text class="label">API Key</text>
        <input v-model="form.dashscopeApiKey" password :maxlength="-1" placeholder="输入百炼 API Key" />
        <text class="apply-link" @click="openApplyUrl(BAILIAN_URL)">去阿里云百炼申请</text>
        <text class="hint">使用通义千问 qwen3.5-flash 提取平台和余额。</text>
      </view>

      <view class="card options">
        <view class="row">
          <text>选图后自动识别</text>
          <switch :checked="form.autoRecognize" color="#c45d3e" @change="form.autoRecognize = $event.detail.value" />
        </view>
        <text class="hint">关闭后，只有点「识别金额」才会发送截图。</text>
        <view class="row">
          <text>在本机记住密钥</text>
          <switch :checked="form.remember" color="#c45d3e" @change="form.remember = $event.detail.value" />
        </view>
        <text class="hint">{{ form.remember ? "密钥将以明文保存在本机应用存储中，请勿在共用设备上开启。" : "密钥仅在本次运行期间有效，应用进程结束后需要重新填写。" }}</text>
      </view>
      <button class="save" @click="save">保存设置</button>
      <button v-if="configured" class="clear" @click="clear">清除密钥并停用识别</button>
    </view>
    <UpdateModal />
  </view>
</template>

<script setup>
import { ref } from "vue";
import UpdateModal from "../../components/UpdateModal.vue";
import { onShow } from "@dcloudio/uni-app";
import { getSettings, isConfigured, saveSettings, clearSettings } from "../../utils/recognitionSettings.js";

const form = ref({ autoRecognize: true, remember: false });
const configured = ref(false);
const BAIDU_OCR_URL = "https://console.bce.baidu.com/ai/#/ai/ocr/overview/index";
const BAILIAN_URL = "https://bailian.console.aliyun.com/";

function openApplyUrl(url) {
  if (!url) return;
  // #ifdef APP-PLUS
  try {
    plus.runtime.openURL(url);
    return;
  } catch (e) {
    // 打开外部浏览器失败时改为复制链接
  }
  // #endif
  uni.setClipboardData({
    data: url,
    success() {
      uni.showToast({ title: "申请地址已复制", icon: "none" });
    },
  });
}

function loadForm() {
  try {
    form.value = getSettings();
    configured.value = isConfigured(form.value);
  } catch {
    uni.showToast({ title: "读取设置失败，请重新配置", icon: "none" });
  }
}

onShow(loadForm);

function goBack() {
  uni.navigateBack();
}

function save() {
  for (const key of ["baiduApiKey", "baiduSecretKey", "dashscopeApiKey"]) {
    if (!form.value[key]?.trim() || /\s/.test(form.value[key].trim())) {
      uni.showToast({ title: "请填全三项密钥，密钥中不能含空格", icon: "none" });
      return;
    }
  }
  try {
    saveSettings(form.value);
    configured.value = true;
    uni.showToast({ title: "已保存", icon: "success" });
  } catch {
    uni.showToast({ title: "保存设置失败，请检查本机存储", icon: "none" });
  }
}

function clear() {
  uni.showModal({
    title: "清除识别密钥？",
    content: "已保存的快照和截图会保留。",
    confirmText: "清除",
    confirmColor: "#c45d3e",
    success({ confirm }) {
      if (!confirm) return;
      try {
        clearSettings();
        loadForm();
        uni.showToast({ title: "已清除", icon: "none" });
      } catch {
        uni.showToast({ title: "清除失败，请重试", icon: "none" });
      }
    },
  });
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
  padding: 16px 20px 40px;
  padding-top: calc(var(--status-bar-height) + 12px);
}
.detail-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 18px;
}
.detail-back,
.detail-placeholder {
  min-width: 48px;
  font-size: 14px;
  color: #6b6b6b;
}
.detail-title {
  font-size: 18px;
  font-weight: 700;
}
.intro, .hint {
  display: block;
  font-size: 13px;
  line-height: 1.65;
  color: #6b625c;
}
.section-title, .label {
  display: block;
  font-weight: 600;
  font-size: 14px;
  margin: 20px 0 9px;
}
.card {
  padding: 16px;
  border-radius: 12px;
  background: #fffdf9;
  border: 1px solid rgba(26, 26, 26, 0.08);
}
.label {
  font-size: 13px;
  margin-top: 14px;
}
.label:first-child { margin-top: 0; }
input {
  font-size: 14px;
  padding: 0 12px;
  height: 42px;
  background: #f5f2ed;
  border-radius: 8px;
}
.apply-link {
  display: inline-block;
  margin-top: 8px;
  font-size: 12px;
  color: #a74a30;
}
.options { margin: 20px 0; }
.row {
  font-size: 14px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.hint { margin-top: 8px; }
.hint + .row {
  margin-top: 14px;
  padding-top: 14px;
  border-top: 1px solid #eee8e0;
}
button { border-radius: 12px; font-size: 15px; line-height: 46px; }
button::after { border: 0; }
.save { background: #1a1a1a; color: #fffdf9; }
.clear { background: transparent; color: #b4432a; margin-top: 8px; }
</style>
