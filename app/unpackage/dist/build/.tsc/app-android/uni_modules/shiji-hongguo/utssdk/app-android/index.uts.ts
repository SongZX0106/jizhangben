import { UTSAndroid } from "io.dcloud.uts"

export function getHelperState(): string {
  const context = UTSAndroid.getAppContext()
  if (context == null) return "missing"
  return HongguoService.state(context)
}

export function setHelperOptions(splash: boolean, swipe: boolean): boolean {
  const context = UTSAndroid.getAppContext()
  if (context == null) return false
  return HongguoService.configure(context, splash, swipe)
}

export function openHelperSettings(): boolean {
  const activity = UTSAndroid.getUniActivity()
  if (activity == null) return false
  return HongguoService.openSettings(activity)
}
