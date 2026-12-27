<template>
  <view class="thumb" :payload="payload" :change:payload="paint.draw">
    <view v-if="!src" class="placeholder">
      <uni-icons v-if="!pdf" type="image" size="24" color="#9d968b" />
      <text v-if="pdf || failed">{{ pdf ? 'PDF' : '点按查看' }}</text>
    </view>
    <image v-else class="picture" mode="aspectFill" :src="src" />
    <text v-if="pdf && src" class="badge">PDF</text>
  </view>
</template>

<script>
import { photoData } from "../../utils/medicalStore.js";
import { isPdf } from "../../utils/medicalRecord.js";

// 串行生成缩略图，给点击预览、相机和识别请求留出间隙。原图不进入档案 JSON。
let queue = Promise.resolve();
export default {
  props: { file: Object },
  data() { return { src: "", payload: "", failed: false }; },
  computed: { pdf() { return isPdf(this.file); } },
  mounted() {
    queue = queue.then(async () => {
      if (this.disposed) return;
      try {
        const data = await photoData(this.file);
        if (this.disposed) return;
        await new Promise(resolve => {
          this.finish = resolve;
          this.timer = setTimeout(() => this.ready(""), 5000);
          this.payload = data;
        });
      } catch { this.failed = true; }
    });
  },
  beforeUnmount() {
    this.disposed = true;
    clearTimeout(this.timer);
    this.finish?.();
  },
  methods: {
    ready(small) {
      clearTimeout(this.timer);
      this.src = small;
      this.failed = !small;
      this.payload = "";
      this.finish?.();
      this.finish = null;
    },
  },
};
</script>

<script module="paint" lang="renderjs">
export default {
  methods: {
    draw(value, old, owner) {
      if (!value) return;
      const image = new Image();
      const finish = data => owner.callMethod("ready", data);
      image.onerror = () => finish("");
      image.onload = () => {
        try {
          const scale = Math.min(1, 280 / Math.max(image.width, image.height));
          const canvas = document.createElement("canvas");
          canvas.width = Math.max(1, Math.round(image.width * scale));
          canvas.height = Math.max(1, Math.round(image.height * scale));
          canvas.getContext("2d").drawImage(image, 0, 0, canvas.width, canvas.height);
          finish(canvas.toDataURL("image/jpeg", 0.82));
        } catch (e) { finish(""); }
      };
      image.src = value;
    },
  },
};
</script>

<style scoped>
.thumb, .picture, .placeholder { width: 100%; height: 100%; }
.thumb { position: relative; overflow: hidden; border-radius: 11px; background: #f0eee6; box-shadow: inset 0 0 0 1px #38382c12; }
.placeholder { display: flex; align-items: center; justify-content: center; flex-direction: column; font-size: 11px; color: #8a6050; }
.badge { position: absolute; bottom: 4px; left: 4px; background: #ac492f; padding: 2px 4px; color: #fff; font-size: 9px; border-radius: 4px; }
</style>
