#version 100
precision highp float;

uniform sampler2D uTexSampler;
uniform int uEffectType;
uniform int uMode;
uniform int uEnabled;
uniform float uIntensity;
uniform float uRadius;
uniform float uThreshold;
uniform float uSpread;
uniform float uOpacity;
uniform float uTime;
uniform float uSeed;
uniform float uScale;
uniform float uSpeed;
uniform float uPositionX;
uniform float uPositionY;
uniform float uDirection;
uniform float uFrequency;
uniform float uAmplitude;
uniform float uPhase;
uniform float uComplexity;
uniform float uTexelX;
uniform float uTexelY;
uniform float uResX;
uniform float uResY;
uniform vec3 uColor;
uniform vec3 uColor2;
uniform vec3 uColor3;
varying vec2 vTexSamplingCoord;

float hash21(vec2 p) {
  p = fract(p * vec2(123.34, 456.21) + uSeed);
  p += dot(p, p + 45.32);
  return fract(p.x * p.y);
}

float noise(vec2 p) {
  vec2 i = floor(p);
  vec2 f = fract(p);
  f = f * f * (3.0 - 2.0 * f);
  float a = hash21(i);
  float b = hash21(i + vec2(1.0, 0.0));
  float c = hash21(i + vec2(0.0, 1.0));
  float d = hash21(i + vec2(1.0, 1.0));
  return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float fbm(vec2 p) {
  float v = 0.0;
  float amp = 0.5;
  for (int i = 0; i < 4; i++) {
    v += amp * noise(p);
    p *= 2.03;
    amp *= 0.5;
  }
  return v;
}

float luma(vec3 c) {
  return dot(c, vec3(0.299, 0.587, 0.114));
}

vec3 screenBlend(vec3 a, vec3 b) {
  return 1.0 - (1.0 - a) * (1.0 - b);
}

vec3 overlayBlend(vec3 a, vec3 b) {
  vec3 low = 2.0 * a * b;
  vec3 high = 1.0 - 2.0 * (1.0 - a) * (1.0 - b);
  return mix(low, high, step(vec3(0.5), a));
}

vec2 rotateVec(vec2 v, float angle) {
  float s = sin(angle);
  float c = cos(angle);
  return vec2(v.x * c - v.y * s, v.x * s + v.y * c);
}

vec2 applyWarp(vec2 uv) {
  vec2 result = uv;
  if (uMode == 0) {
    float phase = uTime * uSpeed + uPhase;
    vec2 offset = vec2(
      sin(uv.y * 6.2831 * uFrequency + phase),
      cos(uv.x * 6.2831 * uFrequency * 0.8 + phase * 1.3)
    );
    offset = rotateVec(offset, uDirection) * uAmplitude * 0.045;
    result += offset;
  } else {
    vec2 p = uv * max(uScale, 0.2) * 2.5;
    float t = uTime * uSpeed * 0.25;
    float n1 = fbm(p + vec2(t, 0.0));
    float n2 = fbm(p * 1.7 - vec2(0.0, t));
    float evolution = 0.5 + uComplexity * 0.1;
    vec2 offset = (vec2(n1, n2) - 0.5) * uAmplitude * 0.08 * evolution;
    result += offset;
  }
  return clamp(result, 0.002, 0.998);
}

vec3 applyGlow(vec3 base, vec2 uv) {
  float stepX = uTexelX * (0.6 + uRadius * 9.0);
  float stepY = uTexelY * (0.6 + uRadius * 9.0);
  if (uMode == 1) {
    stepX *= 3.5;
  }
  vec3 blurred = vec3(0.0);
  float weightSum = 0.0;
  for (int x = -2; x <= 2; x++) {
    for (int y = -2; y <= 2; y++) {
      vec2 offset = vec2(float(x) * stepX, float(y) * stepY);
      float weight = 1.0 - 0.08 * (abs(float(x)) + abs(float(y)));
      blurred += texture2D(uTexSampler, clamp(uv + offset, 0.001, 0.999)).rgb * weight;
      weightSum += weight;
    }
  }
  blurred /= max(weightSum, 0.001);
  vec3 highlights = max(blurred - vec3(uThreshold), vec3(0.0)) /
    max(1.0 - uThreshold, 0.001);
  float pulse = 1.0;
  if (uMode == 2) {
    pulse = 0.65 + 0.35 * sin(uTime * uSpeed * 3.0);
  }
  if (uMode == 5) {
    highlights *= vec3(0.7, 0.35, 1.0);
  }
  vec3 glow = highlights * uColor * uIntensity * pulse;
  if (uMode == 3) {
    vec3 edge = abs(base - blurred);
    glow = edge * uColor * uIntensity * 3.5;
  } else if (uMode == 4) {
    glow = vec3(
      max(blurred.r - uThreshold, 0.0),
      max(blurred.g - uThreshold, 0.0),
      max(blurred.b - uThreshold, 0.0)
    ) * uIntensity;
  } else if (uMode == 6) {
    vec2 p = uv - 0.5;
    float distanceFromCenter = length(p);
    float ring = pow(max(0.0, 1.0 - distanceFromCenter * 2.4), 4.0);
    glow = uColor * ring * (0.7 + 0.3 * sin(atan(p.y, p.x) * 8.0 + uTime)) * uIntensity;
  }
  glow = glow * uSpread + glow * (1.0 - uSpread) * 0.35;
  return mix(base, screenBlend(base, glow), uOpacity);
}

vec3 applyTexture(vec3 base, vec2 uv) {
  float amount = uIntensity * uOpacity;
  if (amount <= 0.001) {
    return base;
  }
  if (uMode == 50) {
    vec2 p = uv * 2.0 - 1.0;
    p.x *= uResX / max(uResY, 1.0);
    float distanceFromCenter = length(p);
    float vignette = smoothstep(0.35, 1.25, distanceFromCenter);
    return base * (1.0 - vignette * min(amount * 1.6, 0.92));
  }
  if (uMode == 0 || uMode == 1 || uMode == 2 || uMode == 8 || uMode == 19) {
    float grainScale = uScale * (uMode == 2 ? 0.45 : 1.0);
    vec2 grainUv = uv * vec2(uResX, uResY) / max(grainScale, 0.1) +
      vec2(uTime * uSpeed * 31.0, uTime * uSpeed * 13.0);
    float grain = (noise(grainUv) - 0.5) * 2.0;
    vec3 result = base + grain * amount * 0.28;
    if (uMode == 2) {
      result = mix(result, result * vec3(1.06, 0.98, 0.9), amount * 0.45);
    }
    if (uMode == 19) {
      result += (vec3(noise(grainUv), noise(grainUv + 7.0), noise(grainUv + 13.0)) - 0.5) * amount * 0.12;
    }
    return result;
  }
  if (uMode == 3 || uMode == 4 || uMode == 16) {
    float spots = 0.0;
    for (int i = 0; i < 7; i++) {
      float fi = float(i);
      vec2 position = vec2(hash21(vec2(fi, uSeed)), hash21(vec2(fi * 3.1, uSeed + 1.0)));
      float d = length((uv - position) * vec2(uResX / max(uResY, 1.0), 1.0));
      spots += smoothstep(0.005, 0.0, d);
    }
    float scratch = step(0.997, hash21(vec2(floor(uv.x * uResX * 0.12), floor(uSeed)))) *
      smoothstep(0.1, 0.9, sin(uv.y * 18.0 + uTime * 0.3));
    vec3 result = base + (spots + scratch) * amount * 0.55;
    if (uMode == 16) {
      result *= 0.92 + 0.08 * sin(uTime * 7.0 + uSeed);
    }
    return result;
  }
  if (uMode == 5 || uMode == 6 || uMode == 7 || uMode == 13 || uMode == 14) {
    vec2 p = uv * max(uScale, 0.2) * 8.0;
    float n = fbm(p + uSeed);
    float pattern = (uMode == 6) ? abs(sin(uv.x * 80.0) * sin(uv.y * 80.0)) : n;
    if (uMode == 14) {
      pattern = smoothstep(0.3, 0.7, fbm(p * 1.7));
    }
    if (uMode == 13) {
      float weave = (sin(uv.x * uResX * 0.7) * 0.5 + 0.5) *
        (sin(uv.y * uResY * 0.7) * 0.5 + 0.5);
      pattern = mix(n, weave, 0.5);
    }
    vec3 result = base * (1.0 - amount * 0.35 + pattern * amount * 0.35);
    if (uMode == 5) {
      result *= vec3(1.03, 0.99, 0.9);
    }
    return result;
  }
  if (uMode == 9 || uMode == 10 || uMode == 18) {
    float line = sin(uv.y * uResY * 1.2 + uTime * uSpeed * 4.0) * 0.5 + 0.5;
    vec3 result = base * (1.0 - line * amount * 0.35);
    if (uMode == 9) {
      float shift = uTexelX * 4.0 * sin(uv.y * 20.0 + uTime * 4.0);
      result.r = texture2D(uTexSampler, clamp(uv + vec2(shift, 0.0), 0.001, 0.999)).r;
      result.b = texture2D(uTexSampler, clamp(uv - vec2(shift, 0.0), 0.001, 0.999)).b;
    }
    if (uMode == 10) {
      float scan = step(0.5, fract(uv.y * uResY / 3.0));
      result *= 0.85 + 0.15 * scan;
    }
    result += (hash21(uv * uResY + uTime) - 0.5) * amount * 0.06;
    return result;
  }
  if (uMode == 11) {
    vec2 pixels = uv * vec2(uResX, uResY) * (0.02 + uScale * 0.02);
    vec2 cell = fract(pixels) - 0.5;
    float d = length(cell);
    float mask = smoothstep(0.5, 0.38, d) * step(0.2, luma(base));
    return mix(base, vec3(1.0), mask * amount * 0.25);
  }
  if (uMode == 12) {
    float levels = 4.0 + uScale * 6.0;
    return floor(base * levels) / levels;
  }
  if (uMode == 15) {
    float shift = (0.002 + uIntensity * 0.015) * (0.3 + uScale * 0.3);
    vec3 result = base;
    result.r = texture2D(uTexSampler, clamp(uv + vec2(shift, 0.0), 0.001, 0.999)).r;
    result.b = texture2D(uTexSampler, clamp(uv - vec2(shift, 0.0), 0.001, 0.999)).b;
    return result;
  }
  if (uMode == 17) {
    vec3 result = base * vec3(1.05, 0.95, 0.78) * (0.9 + 0.1 * sin(uTime * 9.0));
    vec2 p = uv * 2.0 - 1.0;
    result *= 1.0 - smoothstep(0.5, 1.3, length(p)) * 0.4;
    result += (noise(uv * uResX + uTime) - 0.5) * amount * 0.12;
    return result;
  }
  return base;
}

vec3 applyLight(vec3 base, vec2 uv) {
  float amount = uIntensity * uOpacity;
  vec2 position = vec2(uPositionX * 0.5 + 0.5, -uPositionY * 0.5 + 0.5);
  vec2 p = uv - position;
  p.x *= uResX / max(uResY, 1.0);
  float d = length(p);
  float radial = max(0.0, 1.0 - d / max(0.08, uRadius));
  vec3 light = vec3(0.0);
  float angle = atan(p.y, p.x);
  float star = pow(abs(cos(angle * 6.0 + uTime * 0.2)), 8.0);

  if (uMode == 0 || uMode == 9 || uMode == 12 || uMode == 23) {
    light = uColor * (radial * radial * 1.5 + star * radial * 0.9);
  } else if (uMode == 1) {
    float streak = max(0.0, 1.0 - abs(p.y) * 22.0) * max(0.0, 1.0 - abs(p.x) * 0.8);
    light = uColor * streak * 1.2;
  } else if (uMode == 2) {
    float side = smoothstep(0.0, 1.0, 1.0 - uv.x + sin(uv.y * 8.0 + uSeed) * 0.15);
    light = uColor * side * amount * 0.8;
  } else if (uMode == 3 || uMode == 4) {
    light = uColor * radial * radial * 0.9;
  } else if (uMode == 5) {
    light = uColor * radial * 1.2;
    return overlayBlend(base, light * amount);
  } else if (uMode == 6 || uMode == 14) {
    float pulse = 0.5 + 0.5 * sin(uTime * uSpeed * 5.0);
    light = uColor * (0.35 + pulse * 0.65) * 0.9;
    return mix(base, base + light * amount, amount);
  } else if (uMode == 7) {
    float strobe = step(0.5, fract(uTime * max(uSpeed, 0.5) * 2.0));
    light = uColor * strobe * 1.2;
  } else if (uMode == 8) {
    for (int i = 0; i < 5; i++) {
      float fi = float(i);
      vec2 blob = vec2(hash21(vec2(fi, uSeed)), hash21(vec2(fi * 2.3, uSeed + 4.0)));
      float blobD = length((uv - blob) * vec2(uResX / max(uResY, 1.0), 1.0));
      light += uColor * smoothstep(0.12, 0.02, blobD) * 0.25;
    }
  } else if (uMode == 10) {
    light = uColor * smoothstep(0.0, 1.0, uv.y) * 0.8;
  } else if (uMode == 11 || uMode == 17 || uMode == 16) {
    float rays = pow(abs(cos(angle * 10.0 + uSeed)), 14.0);
    light = uColor * rays * radial * 1.1;
    if (uMode == 16) {
      light *= smoothstep(1.0, 0.0, uv.y);
    }
  } else if (uMode == 13 || uMode == 26) {
    float edge = smoothstep(0.45, 0.05, abs(luma(base) - 0.65));
    light = uColor * edge * radial * 0.8;
  } else if (uMode == 15) {
    light = uColor * pow(radial, 1.6) * 1.5;
  } else if (uMode == 18) {
    light = uColor * (max(0.0, 1.0 - abs(p.x) * 18.0) + max(0.0, 1.0 - abs(p.y) * 18.0)) * 0.6;
  } else if (uMode == 19) {
    float edge = smoothstep(0.5, 0.1, abs(luma(base) - 0.5));
    light = uColor * edge * 0.8;
  } else if (uMode == 20) {
    float sweep = smoothstep(0.55, 0.5, abs(fract(uv.x - uTime * uSpeed * 0.08) - 0.5));
    light = uColor * sweep * 1.2;
  } else if (uMode == 21) {
    float pulse = 0.5 + 0.5 * sin(uTime * uSpeed * 3.0);
    light = uColor * radial * pulse * 1.1;
  } else if (uMode == 22) {
    float hue = fract(angle / 6.2831 + uTime * 0.05);
    vec3 rainbow = 0.5 + 0.5 * cos(6.2831 * (hue + vec3(0.0, 0.33, 0.67)));
    light = rainbow * radial * 1.2;
  } else if (uMode == 24) {
    float edge = smoothstep(0.85, 0.35, length(uv * 2.0 - 1.0));
    light = uColor * (1.0 - edge) * 0.8;
  } else if (uMode == 25) {
    light = uColor * radial * smoothstep(1.0, 0.3, d) * 1.4;
  } else if (uMode == 27) {
    return mix(base, uColor, amount * 0.35);
  } else if (uMode == 28) {
    float flicker = 0.5 + 0.5 * noise(vec2(uTime * 8.0, uSeed));
    light = uColor * flicker * 0.6;
  } else if (uMode == 29) {
    light = uColor * (radial * 0.8 + star * 0.3);
  }

  // Direction rotates the light around the anchor for streak-like presets.
  if (uMode == 1 || uMode == 18) {
    p = rotateVec(p, uDirection);
    light = uColor * max(0.0, 1.0 - abs(p.y) * 20.0) * max(0.0, 1.0 - abs(p.x) * 0.7);
  }
  return mix(base, screenBlend(base, light), amount);
}

vec3 applySpectral(vec3 base) {
  float l = clamp(luma(base) * (1.0 + uSpread * 0.5), 0.0, 1.0);
  vec3 mapped = mix(uColor, uColor2, smoothstep(0.0, 0.5, l));
  mapped = mix(mapped, uColor3, smoothstep(0.5, 1.0, l));
  float contrast = 1.0 + (uIntensity - 0.5) * 1.2;
  mapped = clamp((mapped - 0.5) * contrast + 0.5, 0.0, 1.0);
  return mix(base, mapped, clamp(uOpacity, 0.0, 1.0));
}

void main() {
  vec2 uv = vTexSamplingCoord;
  if (uEnabled == 0) {
    gl_FragColor = texture2D(uTexSampler, uv);
    return;
  }
  if (uEffectType == 4) {
    uv = applyWarp(uv);
  }
  vec4 baseSample = texture2D(uTexSampler, clamp(uv, 0.001, 0.999));
  vec3 color = baseSample.rgb;
  if (uEffectType == 1) {
    color = applyGlow(color, uv);
  } else if (uEffectType == 2) {
    color = applyTexture(color, uv);
  } else if (uEffectType == 3) {
    color = applyLight(color, uv);
  } else if (uEffectType == 6) {
    color = applySpectral(color);
  }
  gl_FragColor = vec4(clamp(color, 0.0, 1.0), baseSample.a);
}
