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

in vec3 Position;in vec2 UV0;in vec4 Color;in vec3 Normal;
out vec2 texCoord;out vec4 vColor;out vec3 vNormal;out vec3 vView;out vec3 vPlume;out float plumePos;
void main(){
 vec3 p=Position,n=Normal;vec3 axis=normalize(_PlumeDir);plumePos=-dot(p,axis);
 if(Mode==0.0||Mode==3.0||Mode==5.0){
  float arg=Mode==5.0?-p.y:plumePos;
  float bounded=1.0-exp(-3.0*arg);
  float value=(Mode==5.0?0.0:_ExpandOffset)+_ExpandLinear*arg+_ExpandSquare*arg*arg+_ExpandBounded*bounded;
  p+=n*value;n=normalize(n+(_ExpandLinear+2.0*_ExpandSquare*arg+3.0*_ExpandBounded*exp(-3.0*arg))*axis);
  if(Mode==5.0){p.y=p.y*_ExpandLength-EchoOffset;n.y/=max(abs(_ExpandLength),.000001);plumePos=arg;}
 }
 vec4 view=ObjectToView*vec4(p,1.0);gl_Position=ProjMat*view;
 vNormal=normalize(transpose(mat3(ViewToObject))*n);vView=normalize(-view.xyz);vPlume=normalize(mat3(ObjectToView)*axis);
 texCoord=UV0*TextureST.xy+TextureST.zw;vColor=Color;
}
