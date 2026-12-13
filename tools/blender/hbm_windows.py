"""Small local fitting allowance for the supplied amber panes, in Minecraft axes."""
import numpy as np


def fit_windows(lines, parts):
    # One texel on a 16x16 block is 1/16 block. Embed by just 1/64 of that.
    seam = 1 / 1024
    windows = {p['name']: p for p in parts if p['material'] == 'm_amber_transparent_observationglass'}
    vertices = {key: [] for key in windows}
    group = None
    for i, line in enumerate(lines):
        if line.startswith('g '):
            group = line[2:]
        if group in windows and line.startswith('v '):
            vertices[group].append(i)
    for key, indices in vertices.items():
        sources = windows[key]['sources']
        xyz = np.array([lines[i].split()[1:] for i in indices], dtype=float)
        if sources[0] in ('CZ_Furnace_ObservationGlass', 'CZ_ReceiverTube_ObservationGlass'):
            # Both glass shells are flush with the opaque cylinders above and below.
            # Extend into those rings and recess both skins so the overlap is inside metal.
            moving = sources[0] == 'CZ_ReceiverTube_ObservationGlass'
            center = (0., .37562275) if moving else (1.5, 1.5)
            middle = .40625 if moving else .84375
            radial = xyz[:, [0, 2]] - center
            radius = np.linalg.norm(radial, axis=1)
            if len(xyz) != 156 or not np.allclose(abs(radius - middle), .03125, atol=1e-6):
                raise ValueError('Recheck curved observation window ' + key)
            xyz[:, 1] += np.sign(xyz[:, 1] - xyz[:, 1].mean()) * seam
            xyz[:, [0, 2]] -= radial * (seam * np.sign(radius - middle) / radius)[:, None]
            if not moving:
                # The furnace has closed ends against matching radial jambs. The
                # receiver's ends are exposed and move with its independent bus.
                end = np.abs(radial[:, 0]) / radius > .55
                tangent = np.column_stack((-radial[:, 1], radial[:, 0]))
                xyz[:, [0, 2]] += tangent * (seam * end * np.sign(radial[:, 0]) / radius)[:, None]
        elif sources[0] in ('WD_Glass_Left', 'WS_ObservationGlass_Left', 'AmberGlass_Transfer_Input_Gray'):
            if len(indices) != len(sources) * 36:
                raise ValueError('Recheck rectangular observation window ' + key)
            for pane in xyz.reshape(-1, 36, 3):
                lo, hi = pane.min(axis=0), pane.max(axis=0)
                if not np.all((pane == lo) | (pane == hi)):
                    raise ValueError('Expected an axis-aligned pane')
                pane[:, :2] += np.sign(pane[:, :2] - (lo[:2] + hi[:2]) / 2) * seam
                # Clear the rear rim on EUV and the back of the handles on saw/dicer.
                pane[:, 2] -= seam
        else:
            continue
        for i, point in zip(indices, xyz, strict=True):
            lines[i] = 'v %.8f %.8f %.8f' % tuple(point)
