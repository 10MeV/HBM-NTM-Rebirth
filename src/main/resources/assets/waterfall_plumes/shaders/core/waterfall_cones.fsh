/* Adapted from Waterfall contributors. SPDX-License-Identifier: CC-BY-NC-SA-4.0 */
#version 150
uniform vec4 _StartTint;
uniform vec4 _EndTint;
uniform float _TintFalloff;
uniform float _TintFresnel;
uniform float _Falloff;
uniform float _FalloffStart;
uniform float _Fresnel;
uniform float _FresnelInvert;
uniform float _Brightness;
uniform float _LengthBrightness;
uniform float _ClipBrightness;
uniform float _Noise;
uniform float _NoiseFresnel;
uniform float _FadeIn;
uniform float _FadeOut;
uniform float _ConeLength;
uniform float _Stretch;
uniform float _ExitLength;
uniform float _ExitStart;
uniform float _ConeExpansion;
uniform float _ConeFade;
uniform float _ConeFadeStart;
uniform float _Smoothness;
uniform float _Asymmetry;
uniform float _Seed;
uniform float _SpeedX;
uniform float _SpeedY;
uniform float _TileX;
uniform float _TileY;
uniform float _DirAdjust;
uniform vec3 _PlumeDir;
uniform float _dirAdjust;
uniform float _ExpandOffset;
uniform float _ExpandLinear;
uniform float _ExpandSquare;
uniform float _ExpandBounded;
uniform float _Symmetry;
uniform float _SymmetryStrength;
uniform float _SrcMode;
uniform float _DestMode;
uniform float _ExpandLength;
uniform float _Echos;
uniform float _EchoLength;
uniform float _EchoFalloff;
uniform float _Dimming;
uniform float _FresnelFadeIn;
uniform float _Intensity;
uniform vec4 _Direction;
uniform float _DirectionScale;
uniform float _Strength;
uniform float _Highlight;
uniform float _Blur;
uniform float _Swirl;
uniform float _Scale;
uniform float _Expand;
uniform float _Edge;
uniform float _Resolution;
uniform float _DetailScale;
uniform float _DetailBrightness;
uniform float _Turbulence;
uniform float _Speed;
uniform float _Exponent;
uniform float _DetailStrength;
uniform float _DetailSpeedX;
uniform float _DetailSpeedY;
uniform float _DetailTileX;
uniform float _DetailTileY;

uniform mat4 ModelViewMat; uniform mat4 ProjMat; uniform mat4 ObjectToView; uniform mat4 ViewToObject;
uniform vec3 CameraLocal; uniform float Time; uniform float Seconds; uniform float Mode;
uniform float EchoIndex; uniform float EchoOffset; uniform vec3 Tint; uniform vec4 TextureST;
uniform vec2 ScreenSize; uniform sampler2D Sampler0; uniform sampler2D SceneColor; uniform sampler2D SceneDepth;
uniform sampler2D TranslucentColor;uniform sampler2D TranslucentDepth;
uniform sampler2D CloudColor;uniform sampler2D CloudDepth;uniform float HasTransparencyLayers;
#moj_import <waterfall_plumes:plume_visibility.glsl>
vec3 safeNormalize(vec3 v){return v*inversesqrt(max(dot(v,v),1.0e-12));}
float safePow(float x,float p){if(p==0.0)return 1.0;if(x<0.0&&abs(p-round(p))<1.0e-6)return (mod(abs(round(p)),2.0)<.5?1.0:-1.0)*pow(-x,p);return pow(max(x,0.0),p);}
vec4 safePow(vec4 x,vec4 p){return vec4(safePow(x.x,p.x),safePow(x.y,p.y),safePow(x.z,p.z),safePow(x.w,p.w));}
float wfSmooth(float a,float b,float x){if(abs(b-a)<1.0e-8)return step(a,x);float t=clamp((x-a)/(b-a),0.0,1.0);return t*t*(3.0-2.0*t);}
vec4 wfSmooth(vec4 a,vec4 b,vec4 x){return vec4(wfSmooth(a.x,b.x,x.x),wfSmooth(a.y,b.y,x.y),wfSmooth(a.z,b.z,x.z),wfSmooth(a.w,b.w,x.w));}
vec4 wfSmooth(float a,float b,vec4 x){return wfSmooth(vec4(a),vec4(b),x);}
float wfDot(vec2 a,float b){return a.x*b+a.y*b;}
float wfDot(vec3 a,float b){return (a.x+a.y+a.z)*b;}
vec4 wfMix(float a,float b,vec4 t){return mix(vec4(a),vec4(b),t);}
#define mad(a,b,c) ((a)*(b)+(c))
#define lerp mix
#define saturate(x) clamp(x,0.0,1.0)
#define rcp(x) (1.0/(x))
#define tex2D texture
#define atan2 atan
#define pow safePow
#define normalize safeNormalize
#define smoothstep wfSmooth
vec4 UnityObjectToClipPos(vec4 p){return ProjMat*ObjectToView*p;}
vec4 ComputeScreenPos(vec4 clip){return vec4(clip.xy*.5+clip.w*.5,clip.z,clip.w);}
float LinearEyeDepth(float depth){float z=depth*2.0-1.0;return abs(ProjMat[3][2]/(z+ProjMat[2][2]));}
struct Varying{vec4 vertex;vec3 vert;vec4 uvB;vec4 data;vec4 C;vec4 par;};
float expansion(float y)               {return _ConeExpansion * smoothstep(-rcp(_ConeFade + 0.001), 0.0, y + _ConeFadeStart);}
            
            
            float ylocal(float t, float smoothing)    {return -t * mad(1.0 / mad(-2.0, smoothing, 1.0), abs(t), smoothing / (smoothing - 0.5));}
            
            
            float tlocal(float yloc, float smoothing) {return -sign(yloc) * (smoothing - sqrt(mad(mad(-2.0, smoothing, 1.0), abs(yloc), smoothing * smoothing)));}
            
            
            float rWave(float yloc) {
                int ASgn = int(sign(_Asymmetry - yloc));
                yloc = (yloc - _Asymmetry) / mad(_Asymmetry, ASgn, 1.0);
                int Sstep = int(step(abs(yloc), 1.0 - _Smoothness));
                yloc = mad(ASgn, 1 - Sstep, yloc);
                return mad(yloc, yloc / (_Smoothness - Sstep), Sstep);
            }
            
            
            float radius(float y, float yloc, float r0) { return expansion(y) * (rWave(yloc) - 1.0) + r0; }
            
            
            float intensity(float yavg, float ytex, float rr, float rrMax, float c, out float Falloff) {
                
                Falloff = min(1, exp2(_Falloff * (ytex + _FalloffStart)));
                float Fresnel = 1.0 - pow(rr, 0.6 + rcp(mad(_Fresnel, (1.5 - Falloff), 0.0001)));
                float fadeout = max(0.0, mad(2.0, smoothstep(-0.0001 - _FadeOut, _FadeOut, yavg + _FadeOut * (sqrt(1.0 - rr) - 1.0) + 1.0), -1.0));
                float noise = max(0.0, lerp(lerp(1.0, c, mad(0.6, rr, 0.4) * (_Noise * mad(-0.3, fadeout, 1.3) + _NoiseFresnel * (1.0 - Fresnel))), 1.0, Falloff));
                
                return Falloff * Fresnel * noise * fadeout
                        * smoothstep(-0.0001, _FadeIn, -yavg)                                                                                                                
                        * (1.0 + _FresnelInvert / (_FresnelInvert + 0.3) * (pow((rr + mad(0.2, rrMax, -0.2)) / mad(0.2, rrMax, 0.8), mad(0.3, _FresnelInvert, 1.0)) - 1.0)); 
            }
            
            in vec4 v_vertex;
in vec3 v_vert;
in vec4 v_uvB;
flat in vec4 v_data;
flat in vec4 v_C;
flat in vec4 v_par;
out vec4 fragColor;void main(){
 if ((abs(HasTransparencyLayers) > 0.5 || OccluderMode > 1.5) && gl_FragCoord.z > solidDepth(gl_FragCoord.xy / ScreenSize)) discard;
Varying i;i.vertex=v_vertex;i.vert=v_vert;i.uvB=v_uvB;i.data=v_data;i.C=v_C;i.par=v_par;
                
                vec3 V = i.vert - i.C.xyz;                    
                float Sv = length(V);                           
                V /= Sv;                                        
                i.uvB.zw /= Sv;                                 
                float VV = dot(V.xz, V.xz);
                
                bool Vdir = V.y >= 0;                                               
                bool face = i.data.y > 0.35 ? !gl_FrontFacing : gl_FrontFacing;             
                bool Vy0 = abs(V.y) < 0.005;                                        
                vec2 S01 = (-vec2(float(Vdir), float(!Vdir)) - i.C.y) / V.y;    
                
                
                vec4 Pixel;
                if (i.data.y < 0.15 || i.data.y > 0.25) {
                    
                    float wl = i.data.z - i.data.w;
                    float yc = wfDot(i.data.zw, 0.5);
                    
                    
                    float A = mad(V.y, 4.0 * V.y * i.par.y, -wl * wl * VV);
                    float D = mad(i.uvB.w, i.uvB.w, - 4.0 * A * i.par.w);
                    vec2 Si = (-i.uvB.w + vec2(1.0, -1.0) * sqrt(max(D, 0.000001))) / (2 * A);
                    
                    float Smin;
                    float Smid;
                    if (Vy0) {
                        
                        Smin = max(0.0, clamp(-dot(i.C.xz, V.xz) / VV, S01.x, S01.y));
                        Smid = Smin;
                    }
                    else {
                        
                        Smin = max(0.0, clamp(wfDot(Si, 0.5), S01.x, S01.y));
                    
                        
                        vec2 Scone = (clamp((Vdir ? i.data.wz : i.data.zw), -1.0, 0.0) - i.C.y) / V.y;
                        vec2 Sextr = lerp(clamp(Si.yx, Scone.x, Scone.y), Scone, 0.5);
                        Smid = max(0.0, clamp(Smin, Sextr.x, Sextr.y));
                    }
                    vec2 Srange = face ? vec2(Sv, max(Sv, Smid)) : vec2(min(Sv, Smid), Sv);
                    
                    
                    float c;
                    if (i.data.y < 0.15) {
                        c = length(tex2D(Sampler0, i.uvB.xy).rgb);
                    }
                    else {
                        vec3 Ptex = mad(V, (face ? Si.x : Si.y), i.C.xyz);
                        float umir = _SpeedX * Time;
                        float u = 0.1591549431 * atan2(Ptex.z, Ptex.x) + step(Ptex.z, 0.0);
                        u = 2 * abs(u - umir - floor(u - umir + 0.5)) + umir;
                        i.uvB.xy = (vec2(u, lerp(0.5, 1.0, 1.0 + Ptex.y)) + _Seed) * vec2(_TileX, _TileY) + vec2(-_SpeedX, _SpeedY * _TileY) * Time;
                        c = length(tex2D(Sampler0, i.uvB.xy).rgb);
                        i.vert.y = Ptex.y;
                    }
                    
                    
                    vec3 P = mad(Smin, V, i.C.xyz);
                    float RRw = radius(P.y, clamp(2.0 * (P.y - yc) / wl, -1.0, 1.0), i.data.r);
                    RRw *= RRw;
                    float rr = min(dot(P.xz, P.xz) / RRw, 1.0);
                    float rrMax = i.data.r * i.data.r / RRw;
                    
                    
                    float yavg = mad(wfDot(Srange, 0.5), V.y, i.C.y);
                    float Falloff;
                    float Intensity = intensity(yavg, i.vert.y, rr, rrMax, c, Falloff);
                    vec4 Color = lerp(_EndTint, _StartTint, pow(Falloff, _TintFalloff) * pow(1.001 - rr, _TintFresnel));
                    float Raydepth = (Srange.y - Srange.x);
                    Pixel = Intensity * Color * Raydepth;  
                }
                else if (Vy0) {Pixel = vec4(0.0);}
                else {
                    
                    if (Vdir) {
                        i.uvB.zw = i.uvB.wz;
                        i.par = i.par.yxwz;
                        i.data.zw = i.data.wz;
                    }
                    
                    
                    float detCV = dot(V.xz, vec2(i.C.z, -i.C.x));
                    vec2 Scyl = (-dot(i.C.xz, V.xz) + vec2(-1.0, 1.0) * sqrt(max(0.0, mad(i.C.w, VV, -detCV * detCV)))) / VV;
                    
                    
                    float wl = abs(i.data.z - i.vert.y);
                    float yc = 0.5 * (i.data.z + i.vert.y);
                    vec2 Si;
                    
                    
                    float A = mad(V.y, 4.0 * V.y * i.par.x, -wl * wl * VV);
                    float Smin = -i.uvB.z / (2 * A);
                    float D = mad(i.uvB.z, i.uvB.z, - 4.0 * A * i.par.z);
                    Si.x = Smin + sqrt(max(D, 0.000001)) / (2 * A);
                    
                    
                    Smin = max(0.0, clamp(Smin, S01.x, S01.y));
                    
                    
                    vec2 Scone = (clamp(vec2(i.data.z, i.vert.y), -1.0, 0.0) - i.C.y) / V.y;
                    float Smid = 0.5 * (Sv + clamp(Si.x, Scone.x, Scone.y));
                    vec2 Srange = max(vec2(0.0), vec2(Smid, Sv));
                    
                    
                    vec3 P = mad(Smin, V, i.C.xyz);
                    float RRw = radius(P.y, clamp(2.0 * (P.y - yc) / wl, -1.0, 1.0), i.data.r);
                    RRw *= RRw;
                    float rr = min(dot(P.xz, P.xz) / RRw, 1.0);
                    float rrMax = i.data.r * i.data.r / RRw;
                    
                    
                    P = mad(V, Scyl.y, i.C.xyz);
                    float umir = _SpeedX * Time;
                    float u = 0.1591549431 * atan2(P.z, P.x) + step(P.z, 0.0);
                    u = 2 * abs(u - umir - floor(u - umir + 0.5)) + umir;
                    i.uvB.xy = (vec2(u, lerp(0.5, 1.0, 1.0 + P.y)) + _Seed) * vec2(_TileX, _TileY) + vec2(-_SpeedX, _SpeedY * _TileY) * Time;
                    float c = length(tex2D(Sampler0, i.uvB.xy).rgb);
                    
                    
                    float yavg = mad(wfDot(Srange, 0.5), V.y, i.C.y);
                    float Falloff;
                    float Intensity = intensity(yavg, P.y, rr, rrMax, c, Falloff);
                    vec4 Color = lerp(_EndTint, _StartTint, pow(Falloff, _TintFalloff) * pow(1.001 - rr, _TintFresnel));
                    float Raydepth = (Srange.y - Srange.x);
                    Pixel = Intensity * Color * Raydepth;
                    
                    
                    wl = abs(i.data.w - i.vert.y);
                    yc = 0.5 * (i.data.w + i.vert.y);
                    
                    
                    A = mad(V.y, 4.0 * V.y * i.par.y, -wl * wl * VV);
                    Smin = -i.uvB.w / (2 * A);
                    D = mad(i.uvB.w, i.uvB.w, - 4.0 * A * i.par.w);
                    Si.y = Smin - sqrt(max(D, 0.000001)) / (2 * A);
                    
                    
                    Smin = max(0.0, clamp(Smin, S01.x, S01.y));
                    
                    
                    Scone = (clamp(vec2(i.vert.y, i.data.w), -1.0, 0.0) - i.C.y) / V.y;
                    Smid = 0.5 * (Sv + clamp(Si.y, Scone.x, Scone.y));
                    Srange = max(vec2(0.0), vec2(Sv, Smid));
                    
                    
                    P = mad(Smin, V, i.C.xyz);
                    RRw = radius(P.y, clamp(2.0 * (P.y - yc) / wl, -1.0, 1.0), i.data.r);
                    RRw *= RRw;
                    rr = min(dot(P.xz, P.xz) / RRw, 1.0);
                    rrMax = i.data.r * i.data.r / RRw;
                    
                    
                    P = mad(V, max(0.0, Scyl.x), i.C.xyz);
                    u = 0.1591549431 * atan2(P.z, P.x) + step(P.z, 0.0);
                    u = 2 * abs(u - umir - floor(u - umir + 0.5)) + umir;
                    i.uvB.xy = (vec2(u, lerp(0.5, 1.0, 1.0 + P.y)) + _Seed) * vec2(_TileX, _TileY) + vec2(-_SpeedX, _SpeedY * _TileY) * Time;
                    c = length(tex2D(Sampler0, i.uvB.xy).rgb);
                    
                    
                    yavg = mad(wfDot(Srange, 0.5), V.y, i.C.y);
                    Intensity = intensity(yavg, P.y, rr, rrMax, c, Falloff);
                    Color = lerp(_EndTint, _StartTint, pow(Falloff, _TintFalloff) * pow(1.001 - rr, _TintFresnel));
                    Raydepth = (Srange.y - Srange.x);
                    Pixel += Intensity * Color * Raydepth;
                }
                fragColor = clamp(0.5 * _Brightness * length(vec3(4.0 * _LengthBrightness * V.y, V.xz)) * Pixel, 0.0, _ClipBrightness);
            fragColor.rgb*=Tint*transparentVisibility(gl_FragCoord.xy/ScreenSize,gl_FragCoord.z);}