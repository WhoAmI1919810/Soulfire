"""Check the pixel density, light data, UV coverage and registration of upgraded assets."""
import io
import json
import math
import re
import zipfile
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/soulfire"
MODELS = ASSETS / "models/block"
TEXTURES = ASSETS / "textures"
CLIENT = ROOT / "src/main/java/com/soulfire/client"
JAR = ROOT / "build/moddev/artifacts/neoforge-21.1.250-client-extra-aka-minecraft-resources.jar"
EMISSION = {"block_light": 15, "sky_light": 15, "ambient_occlusion": False}


def sovereign_faces():
    source = (CLIENT / "SoulSovereignModel.java").read_text()
    boxes = re.findall(r'texOffs\((\d+), (\d+)\)\.addBox\(([^)]+)\)', source)
    assert len(boxes) == 415
    for u, v, args in boxes:
        x, y = int(u), int(v)
        w, h, d = [float(arg.strip().rstrip("F")) for arg in args.split(",")[3:6]]
        for left, top, width, height in (
            (d, 0, w, d), (d+w, 0, w, d), (0, d, d, h),
            (d, d, w, h), (d+w, d, d, h), (2*d+w, d, w, h)
        ):
            yield x+left, y+top, width, height


def vanilla_skeleton():
    with zipfile.ZipFile(JAR) as jar:
        data = jar.read("assets/minecraft/textures/entity/skeleton/skeleton.png")
    return np.array(Image.open(io.BytesIO(data)).convert("RGBA"))


def check_models():
    patterns = ["cindered_skull", "crying_soul_altar_*", "soul_sensor_lantern*",
                "soul_brazier_*", "soul_rod", "soul_anchor_charge_*", "soul_anchor_soul_orb",
                "soul_flame_vent_active", "soul_runed_obsidian*", "soul_veined_basalt", "soulfire_lamp"]
    count = 0
    with zipfile.ZipFile(JAR) as jar:
        vanilla_files = set(jar.namelist())
        for pattern in patterns:
            for path in MODELS.glob(pattern + ".json"):
                model = json.loads(path.read_text())
                textures = model["textures"]
                for element in model["elements"]:
                    count += 1
                    w, h, d = np.subtract(element["to"], element["from"])
                    for direction, face in element["faces"].items():
                        for node in (element, face):
                            if "neoforge_data" in node:
                                assert node["neoforge_data"] == EMISSION, path
                            assert "light_emission" not in node, path
                        ref = face["texture"]
                        while ref.startswith("#"):
                            ref = textures[ref[1:]]
                        ns, name = ref.split(":")
                        assert ((TEXTURES / (name+".png")).is_file() if ns == "soulfire"
                                else "assets/minecraft/textures/"+name+".png" in vanilla_files), ref
                        uv = face["uv"]
                        size = (w,d) if direction in ("up","down") else (d,h) if direction in ("east","west") else (w,h)
                        assert min(uv) >= 0 and max(uv) <= 16, (path, uv)
                        assert np.allclose(np.abs(np.subtract(uv[2:],uv[:2])), size), (path.stem, direction, uv, size)
    return count


def check_bone_shading(skeleton):
    """Limb faces must keep vanilla's hand-placed bone clusters (no smooth synthetic gradients):
    luminance on each limb face, embers excluded, has to track vanilla skeleton.png closely."""
    eyes = np.array(Image.open(TEXTURES / "entity/cindered_skeleton_eyes.png").convert("RGBA"))
    vanilla = vanilla_skeleton()
    luminance = lambda a: a[:, :, :3] @ [0.2126, 0.7152, 0.0722]
    bone = (skeleton[:, :, 3] > 0) & (eyes[:, :, 3] == 0)
    minimum = 1.0
    for origin in (0, 40):
        region = np.s_[18:27, origin:origin + 8]
        mask = bone[region]
        corr = np.corrcoef(luminance(skeleton)[region][mask], luminance(vanilla)[region][mask])[0, 1]
        minimum = min(minimum, corr)
    assert minimum >= 0.8, minimum
    return minimum


def check_animations():
    for name in ("soul_sensor_lantern_lit", "soul_anchor_soul_core", "soul_runed_obsidian_activated"):
        path = TEXTURES / "block" / f"{name}.png"
        pixels = np.array(Image.open(path).convert("RGBA"))
        frames = np.split(pixels, pixels.shape[0] // 16)
        animation = json.loads(path.with_suffix(".png.mcmeta").read_text())["animation"]
        assert len(frames) == len({frame.tobytes() for frame in frames}) == 4, name
        assert all(0 <= index < len(frames) for index in animation.get("frames", [])), name
        if name == "soul_anchor_soul_core":
            assert animation["frametime"] == 4
            assert all((frame[7:9, 7:9] == [214, 255, 255, 255]).all() for frame in frames)
    for mask in (TEXTURES / "block").glob("*_glow.png"):
        base = mask.with_name(mask.name.replace("_glow.png", ".png"))
        overlay = np.array(Image.open(mask).convert("RGBA"))
        original = np.array(Image.open(base).convert("RGBA"))
        active = overlay[:, :, 3] != 0
        assert active.any() and not active.all(), mask
        assert np.array_equal(overlay[active], original[active]), mask
        for path in (mask, base):
            if path.with_suffix(".png.mcmeta").exists():
                assert mask.with_suffix(".png.mcmeta").read_bytes() == base.with_suffix(".png.mcmeta").read_bytes()


def main():
    count = check_models()
    check_animations()
    atlas = np.array(Image.open(TEXTURES / "entity/soul_sovereign.png").convert("RGBA"))
    for x,y,w,h in sovereign_faces():
        assert atlas[int(y+h/2),int(x+w/2),3] == 255
        assert atlas[int(y):math.ceil(y+h),int(x):math.ceil(x+w),3].all()
    vanilla = vanilla_skeleton()
    skeleton = np.array(Image.open(TEXTURES / "entity/cindered_skeleton.png"))
    assert np.array_equal(vanilla[:,:,3], skeleton[:,:,3])
    maximum = check_bone_shading(skeleton)
    gaps = (skeleton[20:32,20:28,3] == 0).sum()
    top = Image.open(TEXTURES / "block/crying_soul_altar_top.png").convert("RGB")
    slots = [(1,9),(9,9),(5,1)]
    for stage in ["0","1","2","3","summoning"]:
        model = json.loads((MODELS / f"crying_soul_altar_{stage}.json").read_text())
        skulls = [e for e in model["elements"] if e["faces"].get("up",{}).get("texture") == "#skull_mini"]
        assert [(e["from"][0],e["from"][2]) for e in skulls] == slots[:3 if stage=="summoning" else int(stage)]
        for x,z in slots:
            for j in range(6):
                for i in range(6):
                    color = (109,34,199) if i in (2,3) and j in (2,3) else (17,14,27)
                    assert top.getpixel((x+i,z+j)) == color
    print(f"{count} block elements checked, 2490 opaque UV centers, {gaps} vanilla rib gaps, 3 aligned sockets")
    print(f"Limb bone shading tracks vanilla skeleton.png (min r = {maximum:.2f}); animation and mask checks passed")


if __name__ == "__main__":
    main()
