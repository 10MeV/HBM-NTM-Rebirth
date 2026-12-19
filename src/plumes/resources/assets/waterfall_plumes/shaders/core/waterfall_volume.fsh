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
struct Varying{vec4 vertex;vec4 screenPos;vec3 V;vec3 uvy;vec4 B;vec3 a;vec4 C;vec4 Cam;vec3 y0;};
float ssint(vec2 x){x=clamp(x*x*x,0.0,1.0)*(max(x,1.0)-.5*min(x,1.0));return x.y-x.x;}in vec4 v_vertex;
in vec4 v_screenPos;
in vec3 v_V;
in vec3 v_uvy;
in vec4 v_B;
flat in vec3 v_a;
flat in vec4 v_C;
flat in vec4 v_Cam;
flat in vec3 v_y0;
out vec4 fragColor;void main(){Varying i;i.vertex=v_vertex;i.screenPos=v_screenPos;i.V=v_V;i.uvy=v_uvy;i.B=v_B;i.a=v_a;i.C=v_C;i.Cam=v_Cam;i.y0=v_y0;   
                
                float Sv = length(i.V);                                 
                i.V /= Sv;                                              
                i.B /= Sv;                                              
                float VV = dot(i.V.xz, i.V.xz);
                float CV = dot(i.Cam.xz, i.V.xz);
                float CC = dot(i.Cam.xz, i.Cam.xz);

                
                float VSgn = mad(2.0, step(0.0, i.V.y), -1.0);

                
                float b = mad(-2.0, _ExpandLinear, -10 * _ExpandSquare);
                vec4 A = vec4(mad(i.V.y, i.V.y * i.a, -VV), -VV);
                vec4 D = mad(i.B, i.B, - 4.0 * A * i.C);                                        

                
                vec2 Si = (-i.B.x + vec2(1.0, -1.0) * sqrt(max(D.x,0.0))) / (2 * A.x);                 
                vec2 St = Si;
                vec2 S01 = (vec2(0.0, -1.0) - i.Cam.y) / i.V.y;                               
                vec2 Sbound = (-i.B.yz - vec2(1.0, -1.0) * VSgn * sqrt(max(D.yz,vec2(0.0)))) / (2 * A.yz);   
                vec2 Stex = (-i.B.yw - vec2(1.0, -1.0) * VSgn * sqrt(max(D.yw,vec2(0.0)))) / (2 * A.yw);     
                vec2 dtexfade = 0.8 * (vec2(0.0, -1.0) - i.y0.xz);
                
                
                if (i.V.y >= 0) {
                    Stex = Stex.yx;
                    Sbound = Sbound.yx;
                    S01 = S01.yx;
                    i.y0.xz = i.y0.zx;
                    dtexfade = dtexfade.yx;
                }

                
                if (A.x >= 0) {
                    if (i.Cam.w < 0.15) { Si.x = Sbound.x; St.x = Stex.x; }
                    else if (D.x < 0) { Si = Sbound; St = Stex; }
                    else {
                        if (Si.x < Sv) {
                            Si.y = Sbound.y;
                            St.y = Stex.y;
                            if (Si.x < S01.x) { Si.x = Sbound.x; St.x = Stex.x; }
                        }
                        else {
                            Si.x = Sbound.x;
                            St.x = Stex.x;
                            if (Si.y > S01.y) { Si.y = Sbound.y; St.y = Stex.y; }
                        }
                    }
                }
                else {
                    
                    if (Si.x < S01.x) { Si.x = Sbound.x; St.x = Stex.x; }
                    if (Si.y > S01.y) { Si.y = Sbound.y; St.y = Stex.y; }
                }

                
                vec2 c;                                 
                Si.x = max(0.0, Si.x);                    
                St.x = max(0.0, St.x);                    
                vec3 Ptex = mad(i.V, St.x, i.Cam.xyz);
                vec2 ytex;
                ytex.x = Ptex.y;
                float umir = _SpeedX * Time;
                float u = 0.1591549431 * atan2(Ptex.z, Ptex.x) + step(Ptex.z, 0.0);
                u = 2.0 * abs(u - umir - floor(u - umir + 0.5)) + umir;
                vec2 uv = (vec2(u, lerp(0.5, 1.0, 1.0 + Ptex.y)) + _Seed) * vec2(_TileX, _TileY) + vec2(-_SpeedX, _SpeedY * _TileY) * Time;
                c.x = length(tex2D(Sampler0, uv).rgb);

                
                if (i.Cam.w < 0.15) {
                    uv = i.uvy.xy;
                    ytex.y = i.uvy.z;
                }
                else {
                    Ptex = mad(i.V, St.y, i.Cam.xyz);
                    ytex.y = Ptex.y;
                    u = 0.1591549431 * atan2(Ptex.z, Ptex.x) + step(Ptex.z, 0.0);
                    u = 2.0 * abs(u - umir - floor(u - umir + 0.5)) + umir;
                    uv = (vec2(u, lerp(0.5, 1.0, 1.0 + Ptex.y)) + _Seed) * vec2(_TileX, _TileY) + vec2(-_SpeedX, _SpeedY * _TileY) * Time;
                }
                c.y = length(tex2D(Sampler0, uv).rgb);

                
                vec2 yRange = mad(Si, i.V.y, i.Cam.y);
                if (abs(yRange.x - yRange.y) < 0.0001) { yRange.y += VSgn * 0.0001; }
                float ydelta = yRange.y - yRange.x;
                float Raydepth = Si.y - Si.x;
                
                
                float opaqueDepth = solidDepth(gl_FragCoord.xy/ScreenSize);
                
                
                vec3 objectEntry = mad(Si.x, i.V, i.Cam.xyz);
                vec3 objectExit = mad(Si.y, i.V, i.Cam.xyz);
                
                vec4 clipEntry = UnityObjectToClipPos(vec4(objectEntry, 1));
                vec4 clipExit = UnityObjectToClipPos(vec4(objectExit, 1));
                
                float depthEntry = LinearEyeDepth(clipEntry.z / clipEntry.w * .5 + .5);
                float depthExit = LinearEyeDepth(clipExit.z / clipExit.w * .5 + .5);
                float depthSolid = LinearEyeDepth(opaqueDepth);

                
                if (depthEntry > depthSolid) {
                    
                    discard;
                } else if (depthExit > depthSolid) {
                    
                    Raydepth *= (depthSolid - depthEntry) / (depthExit - depthEntry);
                }

                
                vec4 Ss = wfMix(Si.x, Si.y, vec4(0.069431844, 0.330009478, 0.669990522, 0.930568156));
                vec4 ys = mad(Ss, i.V.y, i.Cam.y);
                vec4 Weights = vec4(0.1739274226, 0.3260725774, 0.3260725774, 0.1739274226);
                
                
                vec4 rr = rcp(mad(ys, mad(i.a.x, ys, b), 1.0));
                vec4 Samples = sqrt(mad(4.0 * _LengthBrightness * _LengthBrightness * i.V.y, i.V.y, VV * rr));

                
                rr *= mad(Ss, mad(VV, Ss, 2.0 * CV), CC);
                Samples *= smoothstep(min(_FadeOut + i.y0.y, -1.0), _FadeOut - 1.0, ys - max(_FadeOut, -1.0 - i.y0.y) * (1.0 - sqrt(1.0 - rr)));
                
                
                vec4 f = min(vec4(0.0), (ys + _FalloffStart));
                f *= -f;
                
                
                vec4 N = exp2(f * 5.0 * _Falloff);
                Samples *= N;
                
                
                if (Raydepth <= 0.0 || dot(Samples, Weights) <= 1.0e-12 || any(isnan(Samples)) || any(isinf(Samples))) discard;
 float Gradient = dot(exp2((f * (_TintFalloff * 5.0) - rr * rr * (_TintFresnel * 5.0))) * Samples, Weights) / dot(Samples, Weights);
                vec4 Color = lerp(_EndTint, _StartTint, Gradient);
                
                
                f = rr - 1.0;
                Samples *= exp2(-10.0 * _FresnelInvert * f * f);
                
                
                f = (_Fresnel + 0.01) * (1.0 - exp2(2.0 * min(vec4(0.0), mad(_FresnelFadeIn, ys, _FresnelFadeIn - 1.0))));    
                f *= f;
                f *= rr / (rr - mad(0.15, f, 1.0));
                N *= exp2(0.5 * _NoiseFresnel * f);
                Samples *= exp2(f);
                
                
                dtexfade = (ytex - i.y0.xz) / dtexfade;
                c = lerp(vec2(1.0), c, min(vec2(1.0), dtexfade * dtexfade));
                N = _Noise * (1.0 - N) * rr;
                Samples *= lerp(vec4(1.0), wfMix(c.x, c.y, (Ss - St.x) / (St.y - St.x)), N);
                
                
                float Fade = dot(Samples, Weights);
                
                
                float Fadein = _FadeIn + 0.0001;
                Fadein = -ssint(-yRange / Fadein) * Fadein / ydelta;
                
                vec4 result = 0.5 * _Brightness * Raydepth * Fade * Fadein * Color; if(any(isnan(result)) || any(isinf(result))) discard; fragColor = clamp(result, 0.0, _ClipBrightness);
            fragColor.rgb*=Tint*transparentVisibility(gl_FragCoord.xy/ScreenSize,gl_FragCoord.z);}