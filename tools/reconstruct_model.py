import bpy, pathlib, math
from mathutils import Vector
p=pathlib.Path.cwd()
bpy.ops.object.select_all(action='SELECT')
bpy.ops.object.delete(use_global=False)
bpy.ops.import_scene.gltf(filepath=str(p/'model.glb'))
meshes=[o for o in bpy.context.scene.objects if o.type=='MESH']
assert len(meshes)==1
o=meshes[0]
bpy.ops.object.select_all(action='DESELECT')
o.select_set(True)
bpy.context.view_layer.objects.active=o
bpy.ops.object.transform_apply(location=True,rotation=True,scale=True)
m=o.data
m.calc_loop_triangles()
assert len(m.loop_triangles)==317466
# Blender imports glTF Y-up as Z-up. Extend lower shaft only.
for v in m.vertices:
    v.co.z+=min(v.co.z,0)*0.25
# Quadric collapse, not silhouette reconstruction.
d=o.modifiers.new('15k geometry','DECIMATE')
d.ratio=14990/len(m.loop_triangles)
d.use_collapse_triangulate=True
bpy.ops.object.modifier_apply(modifier=d.name)
m=o.data
for poly in m.polygons:poly.use_smooth=True
m.calc_loop_triangles()
assert 14000<=len(m.loop_triangles)<=15000,len(m.loop_triangles)
uv=m.uv_layers.active
assert uv is not None
mat=o.active_material
nodes=mat.node_tree.nodes
bsdf=next(n for n in nodes if n.type=='BSDF_PRINCIPLED')
links=bsdf.inputs['Base Color'].links
assert links and links[0].from_node.type=='TEX_IMAGE'
im=links[0].from_node.image
a=p/'src/main/resources/assets/voidscythe'
# A packed glTF image can retain JPEG bytes when simply saved under a PNG name.
# Encode the pixels explicitly, without the Filmic/AgX display transform.
texture=a/'textures/item/void_scythe_reconstructed.png'
scene=bpy.context.scene
scene.view_settings.view_transform='Standard'
scene.render.image_settings.file_format='PNG'
scene.render.image_settings.color_mode='RGBA'
scene.render.image_settings.color_depth='8'
im.save_render(str(texture), scene=scene)
assert texture.read_bytes().startswith(b'\x89PNG\r\n\x1a\n')
bpy.ops.export_scene.gltf(filepath=str(p/'VoidReaper-reconstruction.glb'),export_format='GLB',use_selection=True)
obj=a/'models/item/obj/void_scythe.obj'
# Blender (x,y,z) -> Forge (-y,x,-z), reflection.
with obj.open('w') as f:
    f.write('# Original mesh, quadric decimation to 15k\nmtllib void_scythe.mtl\no void_scythe\n')
    for v in m.vertices:f.write('v %.7f %.7f %.7f\n'%(-v.co.y*1.9,v.co.x*1.9,-v.co.z*1.9))
    for u in uv.data:f.write('vt %.7f %.7f\n'%tuple(u.uv))
    for v in m.vertices:f.write('vn %.7f %.7f %.7f\n'%(-v.normal.y,v.normal.x,-v.normal.z))
    f.write('usemtl scythe\ns 1\n')
    for t in m.loop_triangles:
        f.write('f '+' '.join(f'{v+1}/{l+1}/{v+1}' for v,l in reversed(list(zip(t.vertices,t.loops))))+'\n')
(obj.parent/'void_scythe.mtl').write_text('newmtl scythe\nKd 1 1 1\nd 1\nillum 1\nmap_Kd voidscythe:item/void_scythe_reconstructed\n')
print('Verified triangle count:',len(m.loop_triangles))
