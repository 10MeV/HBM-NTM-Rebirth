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

in vec2 texCoord;in vec4 vColor;in vec3 vNormal;in vec3 vView;in vec3 vPlume;in float plumePos;out vec4 fragColor;
void main(){
 if ((abs(HasTransparencyLayers) > 0.5 || OccluderMode > 1.5) && gl_FragCoord.z > solidDepth(gl_FragCoord.xy / ScreenSize)) discard;

 vec2 uv=texCoord+vec2(_SpeedX*Time,_SpeedY*Time)+vec2(Mode==3.0?0.0:_Seed);
 if(Mode==5.0)uv.y+=EchoIndex*.5;
 vec4 c=texture(Sampler0,uv*vec2(_TileX,_TileY));
 vec3 n=normalize(vNormal),view=normalize(vView),dir=normalize(vPlume);
 vec3 flow=normalize(cross(cross(dir,n),n));vec3 adjusted=normalize(cross(cross(view,flow),flow));
 float viewdot=abs(dot(n,adjusted)),normaldot=dot(n,view);
 float rim=smoothstep(0.0,1.0,saturate(viewdot)),rim2=clamp(1.0-rim,.001,10.0);
 if(Mode==1.0||Mode==2.0||Mode==4.0){
  float nv=Mode==2.0?normaldot:abs(normaldot);
  rim=saturate(smoothstep(0.0,1.0,saturate(nv))+(Mode==4.0?0.0:pow(saturate(abs(dot(dir,view))*_DirAdjust),2.0)));
  rim2=smoothstep(1.0,0.0,saturate(nv));
 }
 float g=min(1.0,(1.0+_FalloffStart)*texCoord.y);
 if(Mode==1.0||Mode==2.0||Mode==4.0)g=texCoord.y;
 if(Mode==5.0)g=min(1.0,(1.0+_FalloffStart-EchoIndex*_EchoFalloff/max(_Echos,1.0))*(1.0-.5*plumePos));
 float fade=pow(g,_Falloff);float grad=pow(fade*(rim*.5+.5),_TintFalloff);
 vec4 gradient=mix(_EndTint,_StartTint,min(1.0,grad));
 vec4 contrast=mix(vec4(.5),c,_Noise);vec4 noise=mix(contrast,vec4(1.0),fade);
 if(Mode==0.0||Mode==3.0||Mode==5.0){
  fade*=smoothstep(0.0,_FadeIn,plumePos);float fOut=_FadeOut+.0001;
  fade*=max(0.0,saturate(viewdot)-max(0.0,(fOut+plumePos-1.0)/fOut));
  if(Mode!=5.0)fade*=1.0-_SymmetryStrength+_SymmetryStrength*pow(cos(_Symmetry*3.1415926535*texCoord.x),2.0);
 }
 if(Mode==3.0){
  float strength=pow(rim,_Fresnel)*pow(rim2,clamp(_FresnelInvert,.001,1.0))*fade*_Strength;
  strength*=transmittedStrength(gl_FragCoord.xy/ScreenSize,gl_FragCoord.z);
  if(strength==0.0)discard;
  float angle=6.0*_Swirl*c.r+4.0*Seconds;vec2 offset=vec2(sin(angle),cos(angle))*(c.r-.5)*strength;
  vec2 screen=gl_FragCoord.xy/ScreenSize;
  // Unity adds offset before projective division; preserve the clip-w dependence.
  screen+=offset*gl_FragCoord.w;
  float radius=saturate(strength),sigma=.5/(_Blur+.0001),sum=0.0;vec4 background=vec4(0.0);
  // The captured scene is RGBA8 with nearest filtering. When the entire kernel
  // fits inside one texel its normalized Gaussian is exactly that texel. Keep the
  // original 25-tap kernel on every boundary, with a guard for coordinate roundoff.
  vec2 centered=abs(fract(screen*ScreenSize)-vec2(.5));
  if(max(centered.x,centered.y)+2.0*radius<.495){
   background=texture(SceneColor,screen);
   sum=1.0;
  }else{
   for(int j=-2;j<=2;j++)for(int k=-2;k<=2;k++){
    float weight=exp(-float(j*j+k*k)*sigma);sum+=weight;
    background+=weight*texture(SceneColor,screen+vec2(j,k)*radius/ScreenSize);
   }
  }
  fragColor=(1.0-_Highlight+_Highlight*(1.0-strength))*background/sum+_Highlight*strength*vec4(1,0,0,1);return;
 }
 if(Mode==2.0){
  vec4 alphaNoise=mix(mix(vec4(.5),c,_Noise),vec4(1.0),pow(g,_Falloff));
  float alpha=clamp(c.a*pow(rim,(1.0-alphaNoise.r+.5*_Noise)*_Fresnel)*pow(rim2,(1.0-alphaNoise.r+.5*_Noise)*_FresnelInvert)*fade*alphaNoise.r*_Intensity*vColor.r,0.0,1.0);
  fragColor=vec4(c.rgb*_StartTint.rgb*Tint,alpha*transmittedStrength(gl_FragCoord.xy/ScreenSize,gl_FragCoord.z));return;
 }
 float dim=Mode==5.0?pow(1.0-EchoIndex/max(_Echos,1.0),_Dimming*(1.0+_EchoFalloff)):1.0;
 vec4 inverseExponent=(vec4(1.0)-noise+.5*_Noise)*_FresnelInvert;
 if(Mode==0.0||Mode==5.0)inverseExponent=clamp(inverseExponent,.001,10.0);
 vec4 power=pow(vec4(rim),(vec4(1.0)-noise+.5*_Noise)*_Fresnel)*pow(vec4(rim2),inverseExponent);
 vec4 emission=clamp(gradient*power*fade*noise*_Brightness*dim*vColor,0.0,Mode==4.0?1.0:_ClipBrightness);
 fragColor=vec4(emission.rgb*Tint*transparentVisibility(gl_FragCoord.xy/ScreenSize,gl_FragCoord.z),1.0);
}
