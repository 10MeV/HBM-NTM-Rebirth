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
            
            in vec3 Position;in vec2 UV0;in vec4 Color;in vec3 Normal;
out vec4 v_vertex;
out vec3 v_vert;
out vec4 v_uvB;
flat out vec4 v_data;
flat out vec4 v_C;
flat out vec4 v_par;
void main(){
                Varying o;
                
                int nConesMax = 12;                                 
                int nVertInterp = 10;                               
                
                float waveStart = _ExitStart - floor(_ExitStart);   
                o.data.y = 0.1 * round(Color.a * 10.0);           
                float wlidx = round(Color.r * nConesMax);         
                float vidx = round(Color.g * nVertInterp);        
                
                
                float stretch = abs(_Stretch) < 0.001 ? 0 : _Stretch;
                float iEnd;
                float wavelength;
                if (stretch == 0) {
                    wavelength = max(_ConeLength, 1 / (nConesMax - 1 + _ExitLength * (1.0 - waveStart)));
                    iEnd = max(0, ceil(1.0 + 1.0 / wavelength - _ExitLength * (1.0 - waveStart)) - 1.0);
                }
                else {
                    float wlMin = 1.0 / ((1.0 - exp2(stretch * (nConesMax - 1.0))) / (1.0 - exp2(stretch)) + _ExitLength * (1.0 - waveStart));
                    wavelength = max(_ConeLength, wlMin);
                    iEnd = _ConeLength <= wlMin ? nConesMax - 1 : max(0, ceil(log2(1.0 + (1.0 - exp2(stretch)) * (-1.0 / wavelength + _ExitLength * (1.0 - waveStart))) / stretch + 1.0) - 1);
                }
                
                
                if ((wlidx > iEnd && (o.data.y < 0.15)) || (wlidx > iEnd + 1 && o.data.y > 0.15)) {
                    o.vertex = vec4(vec3(1.0e20), 1);
                    o.vert = vec3(0, 0, 0);
                    o.uvB = vec4(0, 0, 0, 0);
                    o.data = vec4(0, 0, 0, 0);
                    o.C = vec4(0, 0, 0, 0);
                    o.par = vec4(0, 0, 0, 0);
                }
                
                
                else{
                    
                    if (wlidx > iEnd) {
                        wlidx = iEnd;
                        vidx = nVertInterp;
                        o.data.y = 0.4;
                    }
                    
                    float vertDistSmooth = 1.2;                                                     
                    float y3loc = - 0.9 + _Smoothness;
                    float wl0 = _ExitLength * wavelength;                                           
                    o.data.r = 1.0 + expansion(0.0) * (1.0 - rWave(1.0 - 2.0 * waveStart));         
                    o.C.xyz = CameraLocal;  
                                        
                    
                    float wl;
                    float yc;
                    if (wlidx == 0) {
                        wl = wl0;
                        yc = wl * waveStart;
                    }
                    else {
                        wl = wavelength * exp2(stretch * (wlidx - 1.0));
                        if (stretch == 0) {
                            yc = -wl0 * (1.0 - waveStart) - wavelength * (wlidx - 1.0);
                        }
                        else {
                            yc = -wl0 * (1.0 - waveStart) - (wavelength - wl) / (1.0 - exp2(stretch));
                        }
                    }
                    
                    float wlPrev = wlidx < 1.5 ? wl0 : wl * exp2(-stretch);
                    float ycPrev = yc + 0.5 * wlPrev;
                    vec3 ycone = vec3(yc + wlPrev, yc, yc - wl);
                    yc -= 0.5 * wl;      
                    float tStart = wlidx == 0 ? tlocal(-2.0 * yc / wl, vertDistSmooth) : -1.0;
                    float tEnd = wlidx == iEnd ? tlocal(2.0 * (-1.0 - yc) / wl, vertDistSmooth) : 1.0;
                    float tpos = lerp(tStart, tEnd, vidx / nVertInterp);
                    
                    
                    float yloc = ylocal(tpos, vertDistSmooth); 
                    o.vert.y = yc + 0.5 * yloc * wl;
                    float Radius = radius(o.vert.y, yloc, o.data.r);
                    o.vert.xz = vec4(Position,1.0).xz * Radius;                                           
                    o.vertex = UnityObjectToClipPos(vec4(o.vert, 1));                         
                    
                    
                    vec3 V = o.vert - o.C.xyz;
                    float CV = dot(o.C.xz, V.xz);
                    
                    
                    vec3 RR = vec3(o.data.r - vec2(expansion(ycone.y), expansion(ycone.z)), radius(yc + 0.5 * wl * y3loc, y3loc, o.data.r));
                    RR *= RR;
                    o.C.w = RR.x;
                    
                    
                    float b = 0.5 * (RR.x - RR.y);
                    o.par.y = (RR.z - b * y3loc - wfDot(RR.xy, 0.5)) / mad(y3loc, y3loc, -1.0); 
                    float c = wfDot(RR.xy, 0.5) - o.par.y;
                    
                    
                    o.uvB.w = mad(o.par.y, 8 * V.y * (o.C.y - yc), 2 * wl * mad(b, V.y, -wl * CV)); 
                    o.par.w = mad(o.C.y - yc, mad(o.C.y - yc, 4 * o.par.y, 2 * b * wl), wl * wl * (c - dot(o.C.xz, o.C.xz))); 
                    
                    
                    if (o.data.y > 0.15 && o.data.y < 0.25) {
                        
                        
                        RR =  vec3(o.data.r - expansion(ycone.x), RR.x, radius(ycPrev + 0.5 * wlPrev * y3loc, y3loc, o.data.r));
                        RR.xz *= RR.xz;
                        
                        
                        float b = 0.5 * (RR.x - RR.y);
                        o.par.x = (RR.z - b * y3loc - wfDot(RR.xy, 0.5)) / mad(y3loc, y3loc, -1.0); 
                        float c = wfDot(RR.xy, 0.5) - o.par.x;
                        
                        
                        o.uvB.z = mad(o.par.x, 8 * V.y * (o.C.y - ycPrev), 2 * wlPrev * mad(b, V.y, -wlPrev * CV)); 
                        o.par.z = mad(o.C.y - ycPrev, mad(o.C.y - ycPrev, 4 * o.par.x, 2 * b * wlPrev), wlPrev * wlPrev * (c - dot(o.C.xz, o.C.xz))); 
                        
                        
                        o.data.zw = ycone.xz;
                    }
                    else {
                        o.data.zw = ycone.yz;
                        o.uvB.z = 0.0;
                        o.par.x = 0.0;
                        o.par.z = 0.0;
                    }
                    
                    
                    if (o.data.y < 0.15) {
                        float umir = _SpeedX * Time;
                        float u = 2 * abs((UV0*TextureST.xy+TextureST.zw).x - umir - floor((UV0*TextureST.xy+TextureST.zw).x - umir + 0.5)) + umir;
                        o.uvB.xy = (vec2(u, lerp(0.5, 1.0, 1.0 + o.vert.y)) + _Seed) * vec2(_TileX, _TileY) + vec2(-_SpeedX, _SpeedY * _TileY) * Time;
                    }
                    else {
                        o.uvB.xy = vec2(0.0, 0.0);
                    }
                }
                
            gl_Position=o.vertex;v_vertex=o.vertex;v_vert=o.vert;v_uvB=o.uvB;v_data=o.data;v_C=o.C;v_par=o.par;}