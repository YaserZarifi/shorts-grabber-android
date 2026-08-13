import { NativeModules, NativeEventEmitter } from "react-native";

const { YtDlp } = NativeModules;
export const ytDlpEvents = new NativeEventEmitter(YtDlp);

export const initYtDlp = () => YtDlp.initialize();
export const listShorts = (channelUrl: string) => YtDlp.listShorts(channelUrl);
export const startDownload = (
  videoId: string,
  title: string,
  quality: string,
  jobId: string
) => YtDlp.startDownload(videoId, title, quality, jobId);
export const cancelDownload = (jobId: string) => YtDlp.cancelDownload(jobId);
