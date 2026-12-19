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
struct Varying{vec4 vertex;vec4 screenPos;vec3 V;vec3 uvy;vec4 B;vec3 a;vec4 C;vec4 Cam;vec3 y0;};
float ssint(vec2 x){x=clamp(x*x*x,0.0,1.0)*(max(x,1.0)-.5*min(x,1.0));return x.y-x.x;}in vec3 Position;in vec2 UV0;in vec4 Color;in vec3 Normal;
out vec4 v_vertex;
out vec4 v_screenPos;
out vec3 v_V;
out vec3 v_uvy;
out vec4 v_B;
flat out vec3 v_a;
flat out vec4 v_C;
flat out vec4 v_Cam;
flat out vec3 v_y0;
void main(){
                Varying o;
                                
                
                o.Cam.w = 0.1 * round(Color.a * 10.0); 

                
                o.Cam.xyz = CameraLocal;

                
                vec4 a;
                a.x = mad(_ExpandLinear, _ExpandLinear, -10 * _ExpandSquare);
                vec4 b;
                b.x = mad(-2.0, _ExpandLinear, -10 * _ExpandSquare);

                
                vec3 vertex = Position;
                vertex.xz *= sqrt(mad(vertex.y, mad(a.x, vertex.y, b.x), 1.0));   
                o.vertex = UnityObjectToClipPos(vec4(vertex, 1));               
                o.screenPos = ComputeScreenPos(o.vertex);
                
                
                o.V = vertex - o.Cam.xyz;
                o.uvy.z = vertex.y;
                float CV = dot(o.Cam.xz, o.V.xz);
                float CC = dot(o.Cam.xz, o.Cam.xz);

                
                float R0sphere = length((ViewToObject * vec4(length(ObjectToView[0].xyz) * normalize(ObjectToView[1].xyz),0.0)).xyz); 

                
                vec2 yt = vec2(0.0, -1.0);                                  
                vec2 RRt = mad(yt, mad(a.x, yt, b.x), 1.0);                   
                vec2 dRRt = 2.0 * a.x * yt + b.x;                             
                vec2 y0 = vec2(2 * R0sphere, -1.5);                         
                vec2 Dy = yt - y0;
                
                
                bvec2 hyp = greaterThan(mad(dRRt, (yt-y0), -RRt),vec2(0.0));
                
                
                vec4 c;
                c.x = 1.0;
                a.yz = mix(mad(dRRt,Dy,-RRt)/(Dy*Dy),vec2(0.0),hyp);
                b.yz = mix(dRRt-2.0*a.yz*yt,dRRt,hyp);
                c.yz = mix(-y0*mad(a.yz,y0,b.yz),mad(-yt,dRRt,RRt),hyp);
                
                
                a.w = 0.0;
                b.w = dRRt.y;
                c.w = 1.0 - a.x;
                
                
                o.B = mad(o.V.y, mad(2.0 * a, o.Cam.y, b), -2.0 * CV);  
                o.C = mad(o.Cam.y, mad(o.Cam.y, a, b), c - CC);         
                
                
                o.y0.z = (a.x - 1.0) / dRRt.y;               
                if (o.y0.z >= -1.0) { o.y0.z = -1000000.0; } 
                y0 = mix(y0,yt-RRt/dRRt,hyp);             
                
                
                float D0 = mad(b.x, b.x, -4.0 * a.x * c.x);
                vec2 y0m = (-b.x + sign(a.x) * vec2(1.0, -1.0) * sqrt(max(D0,0.0))) / (2.0 * a.x);   
                if (y0m.x > 0.0 && (y0m.x < y0.x || (y0.x < 0.0001 && y0.x > 0.0))) {
                    y0.x = y0m.x;
                    a.y = a.x;
                    b.y = b.x;
                    c.y = c.x;
                    o.B.y = o.B.x;
                    o.C.y = o.C.x;
                }
                if (y0m.y < -1.0 && (y0m.y > y0.y || (y0.y > -1.0001 && y0.y < -1.0))) {
                    y0.y = y0m.y;
                    a.z = a.x;
                    b.z = b.x;
                    c.z = c.x;
                    o.B.z = o.B.x;
                    o.C.z = o.C.x;
                }
                
                o.y0.xy = y0;   
                o.a = a.xyz;    
                
                
                if (o.Cam.w < 0.15) {
                    float umir = _SpeedX * Time;
                    float u = 2 * abs((UV0*TextureST.xy+TextureST.zw).x - umir - floor((UV0*TextureST.xy+TextureST.zw).x - umir + 0.5)) + umir;
                    o.uvy.xy = (vec2(u, (UV0*TextureST.xy+TextureST.zw).y) + _Seed) * vec2(_TileX, _TileY) + vec2(-_SpeedX, _SpeedY * _TileY) * Time;
                }
                else {
                    o.uvy.xy = vec2(0.0, 0.0);
                }
                
                
            gl_Position=o.vertex;v_vertex=o.vertex;v_screenPos=o.screenPos;v_V=o.V;v_uvy=o.uvy;v_B=o.B;v_a=o.a;v_C=o.C;v_Cam=o.Cam;v_y0=o.y0;}