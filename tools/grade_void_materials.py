"""Recolor the baked UV map without changing a single vertex or UV.
Original PNG input is recreated by reconstruct_model.py before this script.
Blender's Non-Color mode ensures the palette operates on stored RGB values."""
import bpy, numpy as np
from pathlib import Path
a=Path.cwd()/'src/main/resources/assets/voidscythe'
scene=bpy.context.scene
scene.view_settings.view_transform='Raw'
scene.render.image_settings.file_format='PNG'
scene.render.image_settings.color_mode='RGBA'
scene.render.image_settings.color_depth='8'
def load(p):
 im=bpy.data.images.load(str(p),check_existing=False)
 im.colorspace_settings.name='Non-Color'
 w,h=im.size
 buf=np.empty(w*h*4,dtype=np.float32);im.pixels.foreach_get(buf)
 bpy.data.images.remove(im)
 return buf.reshape(h,w,4)
def save(p,rgba):
 h,w,_=rgba.shape
 im=bpy.data.images.new(p.stem,width=w,height=h,alpha=True)
 im.colorspace_settings.name='Non-Color'
 im.pixels.foreach_set(np.ascontiguousarray(rgba,dtype=np.float32).ravel())
 im.save_render(str(p),scene=scene)
 bpy.data.images.remove(im)
def smooth(a,b,x):
 t=np.clip((x-a)/(b-a),0,1);return t*t*(3-2*t)
def grade(src,eclipse):
 rgb=src[:,:,:3]
 lum=.23*rgb[:,:,0]+.58*rgb[:,:,1]+.19*rgb[:,:,2]
 # Separate purple crystal pigment from neutral polished metal.
 violet=smooth(.035,.27,np.maximum(rgb[:,:,0],rgb[:,:,2])-rgb[:,:,1])*smooth(.06,.22,rgb[:,:,2])
 v=lum[:,:,None]
 if eclipse:
  # Night-black metal, pale lilac bevels and hot purple crystal channels.
  steel=np.array([.025,.022,.045])+np.array([.78,.65,.95])*v**2.05
  crystal=np.array([.13,.025,.26])+np.array([.85,.54,.73])*np.clip(v*1.35,0,1)**.68
 else:
  # Graphite metallic body, violet crystal, cool silver edge detail.
  steel=np.array([.018,.021,.036])+np.array([.65,.62,.77])*v**2.35
  crystal=np.array([.055,.009,.15])+np.array([.66,.25,.83])*np.clip(v*1.28,0,1)**.84
 mix=steel*(1-violet[:,:,None])+crystal*violet[:,:,None]
 out=src.copy();out[:,:,:3]=np.clip(mix,0,1);return out
tex=a/'textures/item/void_scythe_reconstructed.png'
original=load(tex)
save(a/'textures/item/void_scythe_eclipse_material.png',grade(original,True))
save(tex,grade(original,False))
# Alternate MTL shares the exact same mesh and UVs.
(a/'models/item/obj/void_scythe_eclipse.mtl').write_text('newmtl scythe\nKd 1 1 1\nd 1\nillum 1\nmap_Kd voidscythe:item/void_scythe_eclipse_material\n')
