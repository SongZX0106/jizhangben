<script>
import { checkAppUpdate } from "./utils/update.js";

export default {
  onLaunch() {
    // 每次冷启动检查一次 GitHub 上的 version.json
    // 无更新或请求失败时静默处理，不影响正常启动
    checkAppUpdate();
  },
};
</script>

<style>
@import url("./static/css2.css");
</style>
