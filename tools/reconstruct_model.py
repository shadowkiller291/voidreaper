import numpy as np, trimesh
from pathlib import Path
from PIL import Image
p=Path.cwd()
scene=trimesh.load(p/'model.glb',force='scene',process=False)
mesh=scene.to_geometry()
assert isinstance(mesh,trimesh.Trimesh)
v=mesh.vertices.copy()
f=mesh.faces.copy()
uv=np.asarray(mesh.visual.uv)
assert len(uv)==len(v)
assert len(f)==317466, len(f)
# Preserve every original blade vertex and triangle. Extend only the lower shaft.
# The original glTF is upright, with its blade at positive Y.
cut=0.0
v[:,1]+=np.minimum(v[:,1]-cut,0)*0.25
mesh.vertices=v
material=mesh.visual.material
im=getattr(material,'baseColorTexture',None)
if im is None: im=getattr(material,'image',None)
assert isinstance(im,Image.Image)
mesh.export(p/'VoidReaper-reconstruction.glb')
# glTF (x,y,z) -> Forge (z,x,-y), reflection requires reversed winding.
v=v[:,[2,0,1]]*np.array([1,1,-1])*1.9
f=f[:,::-1]
m=trimesh.Trimesh(vertices=v,faces=f,process=False)
a=p/'src/main/resources/assets/voidscythe'
obj=a/'models/item/obj/void_scythe.obj'
with obj.open('w') as o:
    o.write('# Original GLB geometry preserved; lower shaft extended\\nmtllib void_scythe.mtl\\no void_scythe\\n'.replace('\\n','\n'))
    for q in v:o.write('v %.7f %.7f %.7f\n'%tuple(q))
    for q in uv:o.write('vt %.7f %.7f\n'%tuple(q))
    for q in m.vertex_normals:o.write('vn %.7f %.7f %.7f\n'%tuple(q))
    o.write('usemtl scythe\ns 1\n')
    for face in f:
        o.write('f '+' '.join(f'{j+1}/{j+1}/{j+1}' for j in face)+'\n')
(obj.parent/'void_scythe.mtl').write_text('newmtl scythe\nKd 1 1 1\nd 1\nillum 1\nmap_Kd voidscythe:item/void_scythe_reconstructed\n')
im.convert('RGBA').save(a/'textures/item/void_scythe_reconstructed.png')
print('Original triangles preserved:',len(f),'bounds:',m.bounds)
