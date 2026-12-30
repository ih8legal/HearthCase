/**
 * Puts one picture and one sound into an MP4 that chats can play: H.264 and AAC.
 * The picture comes from the browser's own encoder. AAC does too, when the browser has it.
 * Otherwise this loads aac.wasm.js, FFmpeg's AAC-LC encoder.
 */

const concat = (parts) => {
  const n = parts.reduce((s, p) => s + p.length, 0);
  const out = new Uint8Array(n);
  let o = 0;
  for (const p of parts) {
    out.set(p, o);
    o += p.length;
  }
  return out;
};
const u8 = (n) => Uint8Array.of(n & 255);
const u16 = (n) => {
  const b = new Uint8Array(2);
  new DataView(b.buffer).setUint16(0, n);
  return b;
};
const u32 = (n) => {
  const b = new Uint8Array(4);
  new DataView(b.buffer).setUint32(0, n >>> 0);
  return b;
};
const i16 = (n) => {
  const b = new Uint8Array(2);
  new DataView(b.buffer).setInt16(0, n);
  return b;
};
const four = (s) => new TextEncoder().encode(s);
const zeros = (n) => new Uint8Array(n);
const box = (type, ...parts) => {
  const body = concat(parts);
  const out = new Uint8Array(8 + body.length);
  new DataView(out.buffer).setUint32(0, out.length);
  out.set(four(type), 4);
  out.set(body, 8);
  return out;
};
const full = (type, version, flags, ...parts) => box(type, u32((version << 24) | flags), ...parts);
const matrix = () =>
  concat([
    u32(0x00010000), u32(0), u32(0),
    u32(0), u32(0x00010000), u32(0),
    u32(0), u32(0), u32(0x40000000),
  ]);

function desc(tag, payload) {
  const len = payload.length;
  const head = [tag];
  if (len < 128) head.push(len);
  else head.push(0x80 | (len >> 7), len & 0x7f);
  return concat([Uint8Array.from(head), payload]);
}

function esds(asc) {
  const dsi = desc(0x05, asc);
  const dcd = desc(0x04, concat([u8(0x40), u8(0x15), u8(0), u8(0), u8(0), u32(128000), u32(128000), dsi]));
  const sl = desc(0x06, u8(2));
  return full("esds", 0, 0, desc(0x03, concat([u16(1), u8(0), dcd, sl])));
}

function splitAdts(adts) {
  const frames = [];
  let i = 0;
  let asc = null;
  while (i + 7 <= adts.length) {
    if (adts[i] !== 0xff || (adts[i + 1] & 0xf0) !== 0xf0) break;
    const header = adts[i + 1] & 1 ? 7 : 9;
    const frameLength = ((adts[i + 3] & 3) << 11) | (adts[i + 4] << 3) | ((adts[i + 5] & 0xe0) >> 5);
    if (frameLength < header || i + frameLength > adts.length) break;
    if (!asc) {
      const profile = (adts[i + 2] & 0xc0) >> 6;
      const freq = (adts[i + 2] & 0x3c) >> 2;
      const chan = ((adts[i + 2] & 1) << 2) | ((adts[i + 3] & 0xc0) >> 6);
      const objectType = profile + 1;
      asc = Uint8Array.of((objectType << 3) | (freq >> 1), ((freq & 1) << 7) | (chan << 3));
    }
    frames.push(adts.subarray(i + header, i + frameLength));
    i += frameLength;
  }
  return { asc, frames };
}

const AAC_RATES = [96000, 88200, 64000, 48000, 44100, 32000, 24000, 22050, 16000, 12000, 11025, 8000];

function planesOf(pcm, channels, inRate, outRate, outChannels) {
  const inFrames = Math.floor(pcm.length / channels);
  const outFrames = Math.max(1, Math.round((inFrames * outRate) / inRate));
  const planes = Array.from({ length: outChannels }, () => new Float32Array(outFrames));
  for (let i = 0; i < outFrames; i++) {
    const pos = (i * inRate) / outRate;
    const a = Math.min(inFrames - 1, Math.floor(pos));
    const b = Math.min(inFrames - 1, a + 1);
    const t = pos - a;
    for (let c = 0; c < outChannels; c++) {
      const from = Math.min(c, channels - 1);
      const s0 = pcm[a * channels + from] / 32768;
      const s1 = pcm[b * channels + from] / 32768;
      planes[c][i] = s0 + (s1 - s0) * t;
    }
  }
  return planes;
}

async function encodeVideo(canvas, frameCount) {
  const chunks = [];
  let avcC = null;
  let failed = null;
  const encoder = new VideoEncoder({
    output: (chunk, meta) => {
      if (meta && meta.decoderConfig && meta.decoderConfig.description) avcC = new Uint8Array(meta.decoderConfig.description);
      const data = new Uint8Array(chunk.byteLength);
      chunk.copyTo(data);
      chunks.push({ data, key: chunk.type === "key" });
    },
    error: (error) => {
      failed = error;
    },
  });
  encoder.configure({
    codec: "avc1.42001f",
    width: canvas.width,
    height: canvas.height,
    bitrate: 1_200_000,
    framerate: 30,
    avc: { format: "avc" },
    hardwareAcceleration: "prefer-software",
    latencyMode: "quality",
  });
  const frameUs = Math.round(1_000_000 / 30);
  for (let i = 0; i < frameCount; i++) {
    const frame = new VideoFrame(canvas, { timestamp: i * frameUs, duration: frameUs });
    encoder.encode(frame, { keyFrame: i % 60 === 0 });
    frame.close();
    // A full queue never delivers the flush on this browser. Let it drain.
    if (encoder.encodeQueueSize > 2) {
      await new Promise((resolve) => {
        const wait = () => {
          if (failed || encoder.encodeQueueSize <= 2) resolve();
          else setTimeout(wait, 10);
        };
        wait();
      });
    }
  }
  await encoder.flush();
  encoder.close();
  if (failed) throw failed;
  if (!avcC || chunks.length === 0) throw new Error("H.264 made no picture");
  return { chunks, avcC };
}

async function encodeAacNative(planes, sampleRate) {
  const supported = await AudioEncoder.isConfigSupported({
    codec: "mp4a.40.2",
    sampleRate,
    numberOfChannels: planes.length,
    bitrate: 128000,
  });
  if (!supported.supported) return null;
  const frames = [];
  let asc = null;
  let failed = null;
  const encoder = new AudioEncoder({
    output: (chunk, meta) => {
      if (meta && meta.decoderConfig && meta.decoderConfig.description) asc = new Uint8Array(meta.decoderConfig.description);
      const data = new Uint8Array(chunk.byteLength);
      chunk.copyTo(data);
      frames.push(data);
    },
    error: (error) => {
      failed = error;
    },
  });
  encoder.configure({ codec: "mp4a.40.2", sampleRate, numberOfChannels: planes.length, bitrate: 128000 });
  const block = 1024;
  const total = planes[0].length;
  for (let offset = 0; offset < total; offset += block) {
    const count = Math.min(block, total - offset);
    const data = new Float32Array(count * planes.length);
    for (let i = 0; i < count; i++) {
      for (let c = 0; c < planes.length; c++) data[i * planes.length + c] = planes[c][offset + i];
    }
    const audio = new AudioData({
      format: "f32",
      sampleRate,
      numberOfFrames: count,
      numberOfChannels: planes.length,
      timestamp: Math.round((offset * 1_000_000) / sampleRate),
      data,
    });
    encoder.encode(audio);
    audio.close();
  }
  await encoder.flush();
  encoder.close();
  if (failed || !asc || frames.length === 0) return null;
  return { frames, asc, kind: "aac" };
}

async function encodeAacWasm(planes, sampleRate) {
  const create = (await import(new URL("aac.wasm.js", document.baseURI).href)).default;
  const m = await create();
  const handle = m._ae_create(sampleRate, planes.length, 128000);
  if (!handle) throw new Error("AAC encoder rejected this sound (" + m._ae_error() + ")");
  const parts = [];
  const take = () => {
    const len = m._ae_output_len(handle);
    if (!len) return;
    const start = m._ae_output_ptr(handle);
    parts.push(m.HEAPU8.slice(start, start + len));
    m._ae_output_reset(handle);
  };
  const block = 1024;
  const total = planes[0].length;
  for (let offset = 0; offset < total; offset += block) {
    const count = Math.min(block, total - offset);
    const at = m._ae_input(handle, count) >> 2;
    const heap = m.HEAPF32;
    for (let c = 0; c < planes.length; c++) heap.set(planes[c].subarray(offset, offset + count), at + c * count);
    const result = m._ae_encode(handle, count);
    if (result < 0) throw new Error("AAC encode failed (" + result + ")");
    take();
  }
  const flushed = m._ae_flush(handle);
  if (flushed < 0) throw new Error("AAC flush failed (" + flushed + ")");
  take();
  m._ae_destroy(handle);
  const split = splitAdts(concat(parts));
  if (!split.asc || split.frames.length === 0) throw new Error("AAC made no sound");
  return { frames: split.frames, asc: split.asc, kind: "aac-wasm" };
}

function mux(video, audio, width, height, sampleRate) {
  const videoBytes = concat(video.chunks.map((chunk) => chunk.data));
  const audioBytes = concat(audio.frames);
  const ftyp = box("ftyp", four("isom"), u32(0x200), four("isom"), four("iso2"), four("avc1"), four("mp41"));
  const mdat = box("mdat", videoBytes, audioBytes);
  const videoOffset = ftyp.length + 8;
  const audioOffset = videoOffset + videoBytes.length;
  const videoDuration = video.chunks.length * 1000;
  const audioDuration = audio.frames.length * 1024;
  const videoMs = Math.round((videoDuration * 1000) / 30000);
  const audioMs = Math.round((audioDuration * 1000) / sampleRate);
  const movieMs = Math.max(videoMs, audioMs);
  const avc1 = box(
    "avc1",
    zeros(6), u16(1), u16(0), u16(0), u32(0), u32(0), u32(0),
    u16(width), u16(height), u32(0x00480000), u32(0x00480000), u32(0), u16(1), zeros(32),
    u16(0x0018), i16(-1), box("avcC", video.avcC),
  );
  const keys = video.chunks.map((chunk, index) => (chunk.key ? index + 1 : 0)).filter((index) => index);
  const table = (entry, count, delta, sizes, offset, sync) => {
    const parts = [
      full("stsd", 0, 0, u32(1), entry),
      full("stts", 0, 0, u32(1), u32(count), u32(delta)),
      full("stsc", 0, 0, u32(1), u32(1), u32(count), u32(1)),
      full("stsz", 0, 0, u32(0), u32(sizes.length), ...sizes.map(u32)),
      full("stco", 0, 0, u32(1), u32(offset)),
    ];
    if (sync) parts.push(full("stss", 0, 0, u32(sync.length), ...sync.map(u32)));
    return box("stbl", ...parts);
  };
  const trak = (id, durationMs, w, h, volume, timescale, duration, entry, count, delta, sizes, offset, sync, handler, name, header) => {
    const tkhd = full(
      "tkhd", 0, 7,
      u32(0), u32(0), u32(id), u32(0), u32(durationMs), u32(0), u32(0),
      u16(0), u16(0), u16(volume), u16(0), matrix(), u32(w << 16), u32(h << 16),
    );
    const mdhd = full("mdhd", 0, 0, u32(0), u32(0), u32(timescale), u32(duration), u16(0x55c4), u16(0));
    const hdlr = full("hdlr", 0, 0, u32(0), four(handler), u32(0), u32(0), u32(0), concat([four(name), u8(0)]));
    const minf = box("minf", header, box("dinf", full("dref", 0, 0, u32(1), full("url ", 0, 1))), table(entry, count, delta, sizes, offset, sync));
    return box("trak", tkhd, box("mdia", mdhd, hdlr, minf));
  };
  const vmhd = full("vmhd", 0, 1, u16(0), u16(0), u16(0), u16(0));
  const smhd = full("smhd", 0, 0, u16(0), u16(0));
  const audioEntry = box(
    "mp4a",
    zeros(6), u16(1), u32(0), u32(0), u16(audio.channels), u16(16), u16(0), u16(0), u32(sampleRate << 16), esds(audio.asc),
  );
  const videoTrak = trak(1, videoMs, width, height, 0, 30000, videoDuration, avc1, video.chunks.length, 1000, video.chunks.map((c) => c.data.length), videoOffset, keys, "vide", "VideoHandler", vmhd);
  const audioTrak = trak(2, audioMs, 0, 0, 0x0100, sampleRate, audioDuration, audioEntry, audio.frames.length, 1024, audio.frames.map((f) => f.length), audioOffset, null, "soun", "SoundHandler", smhd);
  const mvhd = full(
    "mvhd", 0, 0,
    u32(0), u32(0), u32(1000), u32(movieMs), u32(0x00010000), u16(0x0100), u16(0), u32(0), u32(0),
    matrix(), u32(0), u32(0), u32(0), u32(0), u32(0), u32(0), u32(3),
  );
  console.log(`CLIP-MADE ${videoMs} ${audioMs} ${audio.kind}`);
  return concat([ftyp, mdat, box("moov", mvhd, videoTrak, audioTrak)]);
}

function fromB64(value) {
  const binary = atob(value);
  const out = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) out[i] = binary.charCodeAt(i);
  return out;
}

let clipParts = { rgba: [], pcm: [], words: [] };
let clipNumber = 0;

/** Starts a new clip and gives its number. What still comes for an older one, because somebody closed the sheet, is left out. */
export function clipStart() {
  clipParts = { rgba: [], pcm: [], words: [] };
  return ++clipNumber;
}

/** One piece of the picture or the sound. A single huge string does not cross into the page in time. */
export function clipPush(clip, which, part) {
  if (clip !== clipNumber) return;
  clipParts[which].push(part);
}

/** A line on the picture. It is cut off where the picture ends, like `ClipPicture.ellipsize` does it. */
export function clipWords(clip, text, size, weight, baseline, edge, color) {
  if (clip !== clipNumber) return;
  clipParts.words.push({ text, size, weight, baseline, edge, color });
}

function writeWords(context, words, width) {
  for (const { text, size, weight, baseline, edge, color } of words) {
    context.font = `${weight} ${size}px Roboto, system-ui, sans-serif`;
    context.fillStyle = color;
    const fits = (one) => context.measureText(one).width <= width - 2 * edge;
    let shown = text;
    for (let end = text.length; end > 0 && !fits(shown); end--) shown = `${text.slice(0, end)}\u2026`;
    context.fillText(shown, edge, baseline);
  }
}

/** @returns a Uint8Array of the MP4 */
export async function encodeClip(sampleRate, channels, durationMs) {
  const rgbaB64 = clipParts.rgba.join("");
  const pcmB64 = clipParts.pcm.join("");
  const words = clipParts.words;
  clipStart();
  console.log(`CLIP-ENCODE ${Math.round(durationMs)} ${rgbaB64.length} ${pcmB64.length}`);
  const width = 720;
  const height = 720;
  const rgba = fromB64(rgbaB64);
  const canvas = new OffscreenCanvas(width, height);
  const context = canvas.getContext("2d");
  context.putImageData(new ImageData(new Uint8ClampedArray(rgba.buffer), width, height), 0, 0);
  writeWords(context, words, width);
  const videoMs = Math.max(500, Math.round(durationMs));
  const frameCount = Math.max(1, Math.round((videoMs * 30) / 1000));
  const video = await encodeVideo(canvas, frameCount);

  const pcmBytes = fromB64(pcmB64);
  const pcm = new Int16Array(pcmBytes.buffer, pcmBytes.byteOffset, Math.floor(pcmBytes.byteLength / 2));
  const outRate = AAC_RATES.includes(sampleRate) ? sampleRate : 48000;
  const outChannels = channels >= 2 ? 2 : 1;
  const planes = planesOf(pcm, Math.max(1, channels), sampleRate, outRate, outChannels);
  let audio = null;
  try {
    audio = await encodeAacNative(planes, outRate);
  } catch (_) {
    audio = null;
  }
  if (!audio) audio = await encodeAacWasm(planes, outRate);
  audio.channels = outChannels;
  return mux(video, audio, width, height, outRate);
}
