<template>
  <view v-if="current" class="viewer" @touchmove.stop.prevent>
    <view class="row top">
      <text class="counter">{{ position + 1 }} / {{ photos.length }}</text>
      <text>{{ title }}</text>
      <view class="exit" @click="close"><uni-icons type="closeempty" color="#ffffff" size="24" /></view>
    </view>
    <view class="stage">
      <movable-area v-if="src" class="area" scale-area>
        <movable-view class="area" direction="all" :scale="true" :scale-min="1" :scale-max="6" :scale-value="1">
          <image class="area" mode="aspectFit" :src="src" @error="failed" />
        </movable-view>
      </movable-area>
      <view v-else-if="error" class="notice">
        <text>{{ error }}</text>
        <text class="retry" @click="load(position)">重新读取</text>
      </view>
      <text v-else>正在读取…</text>
    </view>
    <view class="row controls">
      <text :class="{ muted: !position }" @click="load(position-1)">上一张</text>
      <text class="hint">双指缩放 · 拖动查看</text>
      <text :class="{ muted: position===photos.length-1 }" @click="load(position+1)">下一张</text>
    </view>
  </view>
</template>
<script setup>
import { ref, computed } from "vue";
import { isPdf } from "../../utils/medicalRecord.js";
import { photoData } from "../../utils/medicalStore.js";
const photos = ref([]), position = ref(0), title = ref(""), src = ref(""), error = ref("");
const current = computed(() => photos.value[position.value]);
let generation = 0;
function open(file, group) {
  photos.value = group.files.filter(item => !isPdf(item));
  title.value = group.title;
  load(photos.value.findIndex(item => item.id === file.id));
}
async function load(index) {
  if (!photos.value[index]) return;
  const token = ++generation;
  position.value = index;
  src.value = error.value = "";
  try {
    const data = await photoData(current.value);
    if (generation === token) src.value = data;
  } catch {
    if (generation === token) failed();
  }
}
function failed() {
  src.value = "";
  error.value = "无法打开这张照片，请确认原件仍在本机";
}
function close() {
  if (!current.value) return false;
  generation++;
  photos.value = [];
  src.value = "";
  return true;
}
defineExpose({ open, close });
</script>
<style scoped>
.viewer { position: fixed; left: 0; right: 0; top: 0; bottom: 0; background: #101413; color: #fff; z-index: 95; display: flex; flex-direction: column; }
.top,.controls { display: flex; justify-content: space-between; align-items: center; padding: 12px 17px; gap: 12px; }
.top { font-size: 15px; }
.counter,.exit { flex: 0 0 54px; }
.exit { text-align: right; padding: 6px 0; }
.stage { flex: 1; min-height: 0; display: flex; align-items: center; justify-content: center; }
.area { width: 100%; height: 100%; }
.controls { padding-bottom: calc(15px + env(safe-area-inset-bottom)); }
.controls text, .retry { padding: 12px 0; }
.hint,.counter { font-size: 12px; color: #c7ceca; }
.muted { opacity: .35; }
.notice { text-align: center; padding: 24px; }
.retry { display: block; color: #f0a488; }
</style>
