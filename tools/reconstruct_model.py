import numpy as np, trimesh
from PIL import Image
from shapely.geometry import Polygon
from shapely.ops import triangulate
from pathlib import Path
p=Path.cwd()
im=Image.open(p/'Meshy_AI_Purple Crystal Scythe Concept.png').convert('RGB')
W,H=im.size
assert (W,H)==(864,1536), (W,H)
parts=[["blade",[[39,569],[40,505],[57,446],[87,389],[126,337],[179,285],[236,246],[300,213],[365,190],[422,175],[448,160],[474,135],[491,151],[515,166],[528,190],[527,224],[509,251],[479,270],[452,256],[421,253],[395,263],[373,285],[351,326],[315,313],[278,310],[239,322],[196,343],[153,375],[115,415],[82,466],[56,521]],14],["rear",[[612,199],[637,183],[664,182],[704,194],[746,220],[779,251],[812,291],[768,270],[725,254],[687,250],[652,258],[624,271],[611,256],[624,237],[617,220]],10],["head",[[580,34],[600,91],[591,119],[601,138],[624,133],[620,151],[638,146],[630,174],[618,190],[622,209],[609,235],[594,249],[595,276],[612,311],[592,359],[585,370],[601,390],[585,414],[585,461],[561,461],[560,415],[544,391],[557,371],[550,353],[538,315],[554,280],[555,250],[537,244],[527,222],[531,201],[516,178],[514,159],[532,166],[528,144],[548,155],[558,171],[563,120],[556,116],[563,89]],16],["shaft",[[560,450],[586,450],[587,1000],[606,1049],[623,1100],[631,1152],[628,1194],[646,1229],[659,1215],[673,1227],[663,1251],[649,1271],[632,1280],[633,1313],[644,1325],[650,1343],[639,1351],[638,1402],[625,1422],[625,1438],[625,1463],[616,1483],[607,1464],[607,1438],[608,1420],[593,1405],[592,1351],[579,1340],[588,1324],[600,1315],[599,1284],[577,1275],[558,1261],[553,1234],[566,1241],[565,1218],[581,1228],[589,1211],[573,1184],[553,1151],[549,1100],[556,1051],[559,1000]],10]]
verts=[]; faces=[]; uv=[]
def transform(x,y,z):
    xx=574+(x-574)*(1.15 if y<420 else 1)
    yy=420+(y-420)*(1.25 if y>420 else 1)
    return ((xx-574)/650,(750-yy)/650,z/650)
for name,coords,depth in parts:
    poly=Polygon(coords).buffer(0)
    ring=np.array(poly.exterior.coords[:-1])
    for sign in [1,-1]:
        for tri in triangulate(poly):
            if not poly.covers(tri):continue
            pts=list(tri.exterior.coords)[:3]; idx=[]
            for x,y in pts:
                idx.append(len(verts)); verts.append(transform(x,y,sign*depth)); uv.append((x/W,1-y/H))
            faces.append(idx if sign<0 else idx[::-1])
    for i in range(len(ring)):
        a,b=ring[i],ring[(i+1)%len(ring)]; idx=[]
        for q,z in [(a,depth),(b,depth),(b,-depth),(a,-depth)]:
            x,y=q;idx.append(len(verts));verts.append(transform(x,y,z));uv.append((x/W,1-y/H))
        faces.extend([idx[:3],[idx[0],idx[2],idx[3]]])
mesh=trimesh.Trimesh(vertices=verts,faces=faces,process=False)
mesh.visual=trimesh.visual.texture.TextureVisuals(uv=np.array(uv),material=trimesh.visual.material.SimpleMaterial(image=im))
assert len(mesh.faces)==494, len(mesh.faces)
mesh.export(p/'VoidReaper-reconstruction.glb')
# Forge axes: source depth -> X, blade width -> Y, shaft -> Z.
# Uniform scaling preserves approved silhouette, unlike per-axis bounding-box fitting.
v=np.asarray(verts)[:,[2,0,1]]*np.array([1,1,-1])*1.5
f=np.asarray(faces)[:,::-1]
m=trimesh.Trimesh(vertices=v,faces=f,process=False)
a=p/'src/main/resources/assets/voidscythe'
obj=a/'models/item/obj/void_scythe.obj'
lines=['# Approved reconstructed VoidReaper, 494 triangles','mtllib void_scythe.mtl','o void_scythe']
lines+=['v %.7f %.7f %.7f'%tuple(x) for x in v]
lines+=['vt %.7f %.7f'%tuple(x) for x in uv]
lines+=['vn %.7f %.7f %.7f'%tuple(x) for x in m.face_normals]
lines+=['usemtl scythe','s off']
for i,face in enumerate(f,1):
    lines.append('f '+' '.join(f'{j+1}/{j+1}/{i}' for j in face))
obj.write_text('\n'.join(lines)+'\n')
(obj.parent/'void_scythe.mtl').write_text('newmtl scythe\nKd 1 1 1\nd 1\nillum 1\nmap_Kd voidscythe:item/void_scythe_reconstructed\n')
im.save(a/'textures/item/void_scythe_reconstructed.png')
print('Approved mesh:',len(f),'triangles; bounds:',m.bounds)
