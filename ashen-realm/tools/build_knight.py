"""Optional low-poly knight asset generator. Run: pip install trimesh numpy; python build_knight.py"""
import trimesh
from pathlib import Path
parts=[]
def add(mesh, xyz, color):
    mesh.apply_translation(xyz)
    mesh.visual.face_colors=color
    parts.append(mesh)
steel=[105,119,139,255]; dark=[45,55,72,255]; gold=[170,125,55,255]; red=[85,35,38,255]
add(trimesh.creation.box([.72,.9,.42]),[0,1.35,0],steel)
add(trimesh.creation.box([.76,.18,.46]),[0,.92,0],gold)
add(trimesh.creation.icosphere(subdivisions=1,radius=.25),[0,2.02,0],steel)
add(trimesh.creation.box([.34,.08,.28]),[0,1.98,.2],dark)
for x in (-.48,.48): add(trimesh.creation.icosphere(subdivisions=1,radius=.25),[x,1.68,0],gold)
for x in (-.53,.53): add(trimesh.creation.cylinder(radius=.13,height=.65,sections=6),[x,1.22,0],steel)
for x in (-.22,.22):
    add(trimesh.creation.cylinder(radius=.16,height=.72,sections=6),[x,.43,0],dark)
    add(trimesh.creation.box([.28,.18,.48]),[x,.12,.1],steel)
add(trimesh.creation.box([.56,.95,.08]),[0,1.35,-.28],red)
add(trimesh.creation.box([.08,.95,.12]),[.78,1.35,.04],steel)
scene=trimesh.Scene()
for i,mesh in enumerate(parts): scene.add_geometry(mesh,node_name=f"part_{i}")
out=Path(__file__).resolve().parents[1]/"assets";out.mkdir(exist_ok=True)
scene.export(out/"ashen_knight.glb")
print("Exported",out/"ashen_knight.glb")