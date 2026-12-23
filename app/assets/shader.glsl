#version 300 es
precision highp float; precision highp int;
in vec2 v; out vec4 aus;
uniform sampler2D uA, uB, uMaske, uGlas, uWisch;
uniform vec4 uCA, uCB; uniform vec2 uMaus; uniform vec3 uBogen;
uniform float uMisch, uT, uH, uHeim, uHell, uFarbe, uNacht, uTag, uGold, uBlau, uNebel, uWind, uWolken, uHitze, uBreit, uBoden, uEis, uNass, uBeschlag, uBlitz, uBogenAn, uTiefe, uLeben, uTrueb, uSonne, uZug, uW, uHor, uKorn, uModus; uniform vec4 uRahmen;
float wu(ivec2 p) { uint n = uint(p.x) * 374761393u + uint(p.y) * 668265263u; n = (n ^ (n >> 13)) * 1274126177u; return float((n ^ (n >> 16)) & 65535u) / 65535.; }
float ra(vec2 p) { vec2 i = floor(p), f = p - i; f = f * f * (3. - 2. * f); ivec2 k = ivec2(i); return mix(mix(wu(k), wu(k + ivec2(1, 0)), f.x), mix(wu(k + ivec2(0, 1)), wu(k + ivec2(1, 1)), f.x), f.y); }
float wo(vec2 p) { return .55 * ra(p) + .28 * ra(p * 2.1 + vec2(7., 0.)) + .17 * ra(p * 4.3 + vec2(0., 3.)); }
vec3 bild(vec2 q, float l) { q = clamp(q, .002, .998); vec3 a = textureLod(uA, uCA.xy + q * uCA.zw, l).rgb; return uMisch > 0. ? mix(a, textureLod(uB, uCB.xy + q * uCB.zw, l).rgb, uMisch) : a; }
vec3 spektrum(float t) { vec3 c = vec3(smoothstep(.45, .85, t) + .45 * smoothstep(.22, .0, t), smoothstep(.2, .5, t) * smoothstep(.95, .62, t), smoothstep(.5, .2, t)); return c * vec3(1.1, .8, 1.25) * smoothstep(0., .16, t) * smoothstep(1., .84, t); }
void main() {
  vec2 P = v * vec2(uW, uW * uH); float HOR = uHor;
  float nah = clamp((v.y - HOR) / (1. - HOR), 0., 1.), land = smoothstep(HOR - .01, HOR + .03, v.y);
  vec2 q = (v - .5) * .955 + .5 + uMaus * (.002 + .014 * nah) * uTiefe;
  vec3 m = texture(uMaske, uCA.xy + q * uCA.zw).rgb * uHeim;
  // Bäume wiegen sich im Wind, der Fluss kräuselt sich, heiße Luft flirrt
  float bw = m.g * uLeben * (.16 + 1.5 * uWind);
  q += bw * vec2(ra(P * .045 + vec2(uT * .9, uT * .2)) - .5 + .45 * (ra(P * .16 + vec2(uT * 2.3, 0.)) - .5), .4 * (ra(P * .12 + vec2(3., uT * 1.7)) - .5)) * .0085;
  q += m.r * uLeben * vec2(sin(P.y * 1.5 + uT * 1.9 + 5. * ra(P * .12)), cos(P.x * .9 + P.y * .7 - uT * 1.5)) * .0011;
  float kante = min(P.x, uW - P.x), hz = uHitze * land * max(1. - smoothstep(0., 40. * uBreit, kante), .75 * exp(-abs(v.y - HOR - .12) * 9.) + .16);
  q += hz * vec2(ra(vec2(P.x * .1, P.y * .34 + uT * 3.1)) - .5, ra(vec2(P.x * .13 + 9., P.y * .3 + uT * 3.7)) - .5) * vec2(.013, .011);
  // Tropfen auf der Scheibe brechen das Bild wie kleine Linsen
  vec4 g = texture(uGlas, v); g.rgb /= max(g.a, .004); float tr = smoothstep(.3, .62, g.a); vec2 nr = (g.rg - .5) * 2.;
  vec2 qg = q + nr * vec2(-.075, -.15) * tr;
  vec3 col = bild(qg, tr * 1.2);
  float l = dot(col, vec3(.3, .59, .11)), gr = land * (1. - tr);
  vec3 himmel = bild(vec2(q.x, HOR * .45), 4.);
  // Wolkenschatten ziehen über das Land
  if (uWolken > 0.) { float s = wo(vec2((v.x - .5) * 2.1 / (.3 + nah) + uZug, 1.5 / (.24 + nah) + uZug * .22)); col *= 1. - uWolken * .46 * land * smoothstep(.42, .66, s); }
  if (uNass > 0.) { col *= 1. - .16 * uNass * gr; col = mix(col, himmel * 1.05, uNass * (m.b * .42 + .05 * gr)); }
  // Raureif auf Wiesen und Dächern
  if (uBoden > 0.) { float n = .5 * ra(P * 1.6) + .5 * ra(P * 3.9); col = mix(col, vec3(.8, .88, .97) * (.35 + .75 * l), uBoden * gr * (.24 + .75 * n * n + .16 * nah) * (1. - m.r)); }
  // Glatteis: Straßen und Wege spiegeln, der Glanz wandert mit Blick und Zeit
  if (uEis > 0.) { float w = pow(ra(vec2(P.x * .05 + P.y * .16 - uT * .32 - uMaus.x * 2.4, P.y * .33 + uMaus.y)), 2.) * 1.6, fl = max(m.b, (1. - uHeim) * .35 * nah) + .1 * gr; col = mix(col, himmel * 1.1 + .1, clamp(uEis * fl * (.35 + w), 0., .85)); col += uEis * fl * pow(w * .62, 6.) * .9 * (.3 + .7 * uTag); }
  // Glanz auf dem Fluss: längliche Lichter aus zwei gegeneinander laufenden Wellen, nur dort, wo sich ohnehin Licht spiegelt
  if (uHeim > 0.) { float wl = ra(P * vec2(.32, 1.25) + uT * vec2(.45, 1.25)) * ra(P * vec2(.55, 1.9) + uT * vec2(-.35, .95)); col += m.r * uLeben * smoothstep(.34, .78, wl) * (.05 + .5 * uSonne) * uTag * smoothstep(.16, .62, dot(col, vec3(.3, .59, .11))) * vec3(1., .96, .88); }
  // Tageslicht
  l = dot(col, vec3(.3, .59, .11)); col = mix(vec3(l), col, uFarbe * (1. - .5 * min(1., uNacht)));
  l = dot(col, vec3(.3, .59, .11)); col = mix(col, vec3(l) * vec3(.84, .93, 1.06), .5 * uTrueb) * (1. - .42 * uTrueb);
  col *= mix(vec3(1.), vec3(.2, .25, .41), uNacht) * uHell;
  col = mix(col, col * vec3(1.16, .98, .74) + vec3(.09, .035, 0.), uGold * (.55 + .45 * (1. - v.x))); col = mix(col, col * vec3(.72, .84, 1.22) + vec3(0., .008, .03), uBlau * .7);
  // Regenbogen, davor Dunst und Nebel: in der Ferne dichter
  if (uBogenAn > 0.) { float r = length(P - uBogen.xy) / uBogen.z, d = uBogenAn * smoothstep(.8, .12, nah) * (.6 + .7 * wo(P * .012 + uT * .012)); vec3 b = spektrum((r - .945) / .085); b = mix(vec3(dot(b, vec3(.33))), b * vec3(1., 1., .8), .8) * .4 + spektrum((1.3 - r) / .11) * .06 + vec3(.9, .95, 1.) * .035 * smoothstep(.97, .7, r); col += b * d * (1.05 - .55 * col); }
  if (uNebel > 0.) { float n = wo(vec2(v.x * 3.2 + uT * .035, v.y * 5.5 - uT * .008)) * .75 + .55 * ra(vec2(v.x * 1.7 - uT * .05, v.y * 3.)); vec3 nf = mix(vec3(.1, .125, .17), vec3(.8, .84, .88), uTag); col = mix(col, nf, clamp(uNebel * mix(1.05, .42, pow(nah, .7)) * (.42 + .8 * n), 0., .95)); }
  col += uBlitz * (vec3(.33, .39, .5) * (.25 + 1.4 * l) + .1 * (1. - nah));
  // Beschlagene Scheibe: unscharf, milchig, von den Rändern her; Tropfen und Maus wischen sie frei
  if (uBeschlag > 0.) {
    float d = min(kante, min(P.y, uW * uH - P.y)), fo = mix(.62, 1., 1. - smoothstep(4., 74. * uBreit, d + 26. * (wo(P * .035) - .5))), be = clamp(uBeschlag * fo * (.8 + .4 * wo(P * .06 + 5.)), 0., 1.) * (1. - texture(uWisch, v).r) * (1. - tr);
    if (be > .004) { float x = .011; vec3 w = (bild(q + vec2(x, x * .7), 4.6) + bild(q - vec2(x, x * .7), 4.6) + bild(q + vec2(-x, x), 4.6) + bild(q + vec2(x, -x), 4.6)) * .25; float lw = dot(w, vec3(.33)); w = mix(vec3(lw), w, .75) * mix(vec3(1.), vec3(.2, .25, .41), uNacht) * uHell;
      float ko = ra(P * 2.7) * .6 + ra(P * 5.1) * .4; w = mix(w, mix(vec3(.13, .16, .21), vec3(.83, .87, .91), uTag), .27) * (.93 + .14 * ko); if (uNebel > 0.) w = mix(w, mix(vec3(.1, .125, .17), vec3(.8, .84, .88), uTag), min(.6, uNebel * .5)); col = mix(col, w, be * .93); }
  }
  if (tr > 0.) { float li = max(0., dot(nr, vec2(-.6, -.75))), sch = max(0., dot(nr, vec2(.5, .8))); float hl = .22 + .78 * max(uTag, uBlitz); col = mix(col, col * 1.25 + himmel * .22, tr); col = col * (1. - tr * .34 * pow(li, 2.)) + tr * (.42 * pow(sch, 2.2) * (.4 + himmel) + .95 * pow(li, 16.)) * hl; }
  col += (wu(ivec2(gl_FragCoord.xy)) - .5) * uKorn;   // feines Korn gegen Farbstufen
  // Teilbilder für die Bewegung: nur Fluss und Bäume (1) oder flirrende Luft (2), weich ausgeblendet
  float a = 1.; if (uModus > .5) { float rd = min(min(v.x - uRahmen.x, uRahmen.z - v.x) * uW, min(v.y - uRahmen.y, uRahmen.w - v.y) * uW * uH); a = smoothstep(0., 9., rd) * clamp(uModus < 1.5 ? max(m.r * 1.8, m.g * 1.5) : hz * 2.4, 0., 1.); }
  aus = vec4(clamp(col, 0., 1.) * a, a);
}
