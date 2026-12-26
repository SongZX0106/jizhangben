<template>
  <view class="page"></view>
</template>

<script setup>
import { onLoad } from "@dcloudio/uni-app";

onLoad(() => {
  uni.redirectTo({ url: "/pages/settings/recognition" });
});
</script>

<style scoped>
.page {
  min-height: 100vh;
  background: #f5f2ed;
}
</style>
