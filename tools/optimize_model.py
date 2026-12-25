import bpy, pathlib, math
from mathutils import Vector
root=pathlib.Path.cwd()
out=root/'src/main/resources/assets/voidscythe/models/item/obj/void_scythe.obj'
old=[list(map(float,l.split()[1:4])) for l in out.read_text().splitlines() if l.startswith('v ')]
lo=[min(v[i] for v in old) for i in range(3)]
hi=[max(v[i] for v in old) for i in range(3)]
bpy.ops.object.select_all(action='SELECT')
bpy.ops.object.delete(use_global=False)
bpy.ops.import_scene.gltf(filepath=str(root/'model.glb'))
meshes=[o for o in bpy.context.scene.objects if o.type=='MESH']
assert len(meshes)==1, 'Expected one source mesh'
o=meshes[0]
bpy.context.view_layer.objects.active=o
o.select_set(True)
bpy.ops.object.transform_apply(location=True,rotation=True,scale=True)
o.data.calc_loop_triangles()
n=len(o.data.loop_triangles)
d=o.modifiers.new('30k','DECIMATE')
d.ratio=min(1,29990/n)
d.use_collapse_triangulate=True
bpy.ops.object.modifier_apply(modifier=d.name)
m=o.data
for p in m.polygons:p.use_smooth=True
m.calc_loop_triangles()
assert 28000<=len(m.loop_triangles)<=30000, len(m.loop_triangles)
# Export source-space optimized reference with embedded material.
bpy.ops.export_scene.gltf(filepath=str(root/'VoidReaper-30k.glb'),export_format='GLB',use_selection=True)
# Match existing Forge model axis convention and bounding box.
raw=[(-v.co.y,v.co.x,-v.co.z) for v in m.vertices]
a=[min(v[i] for v in raw) for i in range(3)]
b=[max(v[i] for v in raw) for i in range(3)]
scale=[(hi[i]-lo[i])/(b[i]-a[i]) for i in range(3)]
verts=[tuple(lo[i]+(v[i]-a[i])*scale[i] for i in range(3)) for v in raw]
uv=m.uv_layers.active
assert uv is not None
lines=['# VoidReaper 30k; existing Forge bounds retained','mtllib void_scythe.mtl','o void_scythe']
lines+=['v %.7f %.7f %.7f'%v for v in verts]
lines+=['vt %.7f %.7f'%tuple(u.uv) for u in uv.data]
for v in m.vertices:
    n=v.normal
    t=Vector((-n.y/scale[0],n.x/scale[1],-n.z/scale[2])).normalized()
    lines.append('vn %.7f %.7f %.7f'%tuple(t))
lines+=['usemtl scythe','s 1']
for t in m.loop_triangles:
    # axis mapping reverses orientation
    pairs=list(zip(t.vertices,t.loops))
    lines.append('f '+' '.join(f'{v+1}/{l+1}/{v+1}' for v,l in reversed(pairs)))
out.write_text('\n'.join(lines)+'\n')
print('Verified triangles:',len(m.loop_triangles),'bounds:',lo,hi)
