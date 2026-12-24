param(
    [string]$OutFile = (Join-Path $PSScriptRoot 'preview.png')
)

Add-Type -AssemblyName System.Drawing

$repoRoot  = Split-Path -Parent $PSScriptRoot
$resRoot   = Join-Path $repoRoot 'common\src\main\resources\assets\reverseterminal'
$basePath  = Join-Path $resRoot 'models\part\reverse_terminal_base.json'
$actPath   = Join-Path $resRoot 'models\part\reverse_terminal_active.json'

$csharp = @"
using System;
using System.Collections.Generic;
using System.Drawing;
using System.Drawing.Imaging;

public class RTPreviewRenderer {
    public struct FaceDef {
        public string Dir;
        public float U1, V1, U2, V2;
        public Bitmap Tex;
        public int TintIndex;
        public bool Shade;
    }
    public class BoxDef {
        public float X1, Y1, Z1, X2, Y2, Z2;
        public List<FaceDef> Faces = new List<FaceDef>();
    }
    public struct ColorSet {
        public int Dark, Med, Bright;
        public int Get(int tint) {
            if (tint == 1) return Dark;
            if (tint == 2) return Med;
            if (tint == 3) return Bright;
            if (tint == 4) {
                int r = (((Bright >> 16) & 255) + ((Med >> 16) & 255)) / 2;
                int g = (((Bright >> 8) & 255) + ((Med >> 8) & 255)) / 2;
                int b = ((Bright & 255) + (Med & 255)) / 2;
                return (r << 16) | (g << 8) | b;
            }
            return 0xFFFFFF;
        }
    }

    static Color Sample(Bitmap tex, float u, float v) {
        int px = (int)Math.Floor(u * tex.Width / 16.0f);
        int py = (int)Math.Floor(v * tex.Height / 16.0f);
        if (px < 0) px = 0; if (px >= tex.Width) px = tex.Width - 1;
        if (py < 0) py = 0; if (py >= tex.Height) py = tex.Height - 1;
        return tex.GetPixel(px, py);
    }

    public static Bitmap Render(List<BoxDef> boxes, ColorSet col, int width, int height, float yawDeg, float pitchDeg, float scale, Color bg) {
        var bmp = new Bitmap(width, height, PixelFormat.Format32bppArgb);
        using (var g = Graphics.FromImage(bmp)) { g.Clear(bg); }
        float[,] zbuf = new float[width, height];
        for (int y = 0; y < height; y++)
            for (int x = 0; x < width; x++)
                zbuf[x, y] = float.NegativeInfinity;

        double yr = yawDeg * Math.PI / 180.0;
        double pr = pitchDeg * Math.PI / 180.0;
        double cy = Math.Cos(yr), sy = Math.Sin(yr);
        double cp = Math.Cos(pr), sp = Math.Sin(pr);
        float cx = 8f, cym = 8f, cz = 2.5f;

        Func<float, float, float, float[]> proj = (x, y, z) => {
            double dx = x - cx, dy = y - cym, dz = z - cz;
            double x1 = dx * cy - dz * sy;
            double z1 = dx * sy + dz * cy;
            double y2 = dy * cp - z1 * sp;
            double z2 = dy * sp + z1 * cp;
            return new float[] { width * 0.5f + (float)(x1 * scale), height * 0.5f - (float)(y2 * scale), (float)z2 };
        };

        foreach (var b in boxes) {
            foreach (var f in b.Faces) {
                if (f.Tex == null) continue;
                float[][] v3 = new float[4][];
                float[][] uv = new float[4][];
                float shade = 1.0f;
                switch (f.Dir) {
                    case "north":
                        v3[0] = new[]{b.X2, b.Y2, b.Z1}; uv[0] = new[]{f.U1, f.V1};
                        v3[1] = new[]{b.X1, b.Y2, b.Z1}; uv[1] = new[]{f.U2, f.V1};
                        v3[2] = new[]{b.X1, b.Y1, b.Z1}; uv[2] = new[]{f.U2, f.V2};
                        v3[3] = new[]{b.X2, b.Y1, b.Z1}; uv[3] = new[]{f.U1, f.V2};
                        shade = 0.86f; break;
                    case "south":
                        v3[0] = new[]{b.X1, b.Y2, b.Z2}; uv[0] = new[]{f.U1, f.V1};
                        v3[1] = new[]{b.X2, b.Y2, b.Z2}; uv[1] = new[]{f.U2, f.V1};
                        v3[2] = new[]{b.X2, b.Y1, b.Z2}; uv[2] = new[]{f.U2, f.V2};
                        v3[3] = new[]{b.X1, b.Y1, b.Z2}; uv[3] = new[]{f.U1, f.V2};
                        shade = 0.86f; break;
                    case "east":
                        v3[0] = new[]{b.X2, b.Y2, b.Z2}; uv[0] = new[]{f.U1, f.V1};
                        v3[1] = new[]{b.X2, b.Y2, b.Z1}; uv[1] = new[]{f.U2, f.V1};
                        v3[2] = new[]{b.X2, b.Y1, b.Z1}; uv[2] = new[]{f.U2, f.V2};
                        v3[3] = new[]{b.X2, b.Y1, b.Z2}; uv[3] = new[]{f.U1, f.V2};
                        shade = 0.68f; break;
                    case "west":
                        v3[0] = new[]{b.X1, b.Y2, b.Z1}; uv[0] = new[]{f.U1, f.V1};
                        v3[1] = new[]{b.X1, b.Y2, b.Z2}; uv[1] = new[]{f.U2, f.V1};
                        v3[2] = new[]{b.X1, b.Y1, b.Z2}; uv[2] = new[]{f.U2, f.V2};
                        v3[3] = new[]{b.X1, b.Y1, b.Z1}; uv[3] = new[]{f.U1, f.V2};
                        shade = 0.68f; break;
                    case "up":
                        v3[0] = new[]{b.X1, b.Y2, b.Z1}; uv[0] = new[]{f.U1, f.V1};
                        v3[1] = new[]{b.X2, b.Y2, b.Z1}; uv[1] = new[]{f.U2, f.V1};
                        v3[2] = new[]{b.X2, b.Y2, b.Z2}; uv[2] = new[]{f.U2, f.V2};
                        v3[3] = new[]{b.X1, b.Y2, b.Z2}; uv[3] = new[]{f.U1, f.V2};
                        shade = 1.0f; break;
                    case "down":
                        v3[0] = new[]{b.X1, b.Y1, b.Z2}; uv[0] = new[]{f.U1, f.V1};
                        v3[1] = new[]{b.X2, b.Y1, b.Z2}; uv[1] = new[]{f.U2, f.V1};
                        v3[2] = new[]{b.X2, b.Y1, b.Z1}; uv[2] = new[]{f.U2, f.V2};
                        v3[3] = new[]{b.X1, b.Y1, b.Z1}; uv[3] = new[]{f.U1, f.V2};
                        shade = 0.52f; break;
                }
                if (!f.Shade) shade = 1.0f;
                float[][] p = new float[4][];
                for (int i = 0; i < 4; i++) p[i] = proj(v3[i][0], v3[i][1], v3[i][2]);
                float area = (p[1][0] - p[0][0]) * (p[2][1] - p[0][1]) - (p[1][1] - p[0][1]) * (p[2][0] - p[0][0]);
                if (area <= 0.0001f) continue;

                int tintRgb = col.Get(f.TintIndex);
                float tr = ((tintRgb >> 16) & 255) / 255.0f;
                float tg = ((tintRgb >> 8) & 255) / 255.0f;
                float tb = (tintRgb & 255) / 255.0f;

                int[][] tris = new int[][] { new[]{0,1,2}, new[]{0,2,3} };
                foreach (var tri in tris) {
                    var a = p[tri[0]]; var bb = p[tri[1]]; var c = p[tri[2]];
                    var ua = uv[tri[0]]; var ub = uv[tri[1]]; var uc = uv[tri[2]];
                    int minX = Math.Max(0, (int)Math.Floor(Math.Min(a[0], Math.Min(bb[0], c[0]))));
                    int maxX = Math.Min(width - 1, (int)Math.Ceiling(Math.Max(a[0], Math.Max(bb[0], c[0]))));
                    int minY = Math.Max(0, (int)Math.Floor(Math.Min(a[1], Math.Min(bb[1], c[1]))));
                    int maxY = Math.Min(height - 1, (int)Math.Ceiling(Math.Max(a[1], Math.Max(bb[1], c[1]))));
                    float denom = (bb[1] - c[1]) * (a[0] - c[0]) + (c[0] - bb[0]) * (a[1] - c[1]);
                    if (Math.Abs(denom) < 1e-6f) continue;
                    for (int py = minY; py <= maxY; py++) {
                        for (int px = minX; px <= maxX; px++) {
                            float fx = px + 0.5f, fy = py + 0.5f;
                            float w1 = ((bb[1] - c[1]) * (fx - c[0]) + (c[0] - bb[0]) * (fy - c[1])) / denom;
                            float w2 = ((c[1] - a[1]) * (fx - c[0]) + (a[0] - c[0]) * (fy - c[1])) / denom;
                            float w3 = 1.0f - w1 - w2;
                            if (w1 < -0.001f || w2 < -0.001f || w3 < -0.001f) continue;
                            float z = w1 * a[2] + w2 * bb[2] + w3 * c[2];
                            if (z < zbuf[px, py] - 0.002f) continue;
                            float u = w1 * ua[0] + w2 * ub[0] + w3 * uc[0];
                            float v = w1 * ua[1] + w2 * ub[1] + w3 * uc[1];
                            Color tc = Sample(f.Tex, u, v);
                            if (tc.A < 128) continue;
                            zbuf[px, py] = z;
                            int rr = Math.Min(255, Math.Max(0, (int)Math.Round(tc.R * tr * shade)));
                            int gg = Math.Min(255, Math.Max(0, (int)Math.Round(tc.G * tg * shade)));
                            int bl = Math.Min(255, Math.Max(0, (int)Math.Round(tc.B * tb * shade)));
                            bmp.SetPixel(px, py, Color.FromArgb(255, rr, gg, bl));
                        }
                    }
                }
            }
        }
        return bmp;
    }
}
"@

Add-Type -TypeDefinition $csharp -ReferencedAssemblies System.Drawing

$texCache = @{}
function Load-Tex([string]$relId) {
    $clean = $relId -replace '^reverseterminal:', ''
    $path = Join-Path $resRoot ("textures\" + ($clean -replace '/', '\') + ".png")
    if (-not $texCache.ContainsKey($path)) {
        $texCache[$path] = [System.Drawing.Bitmap]::FromFile($path)
    }
    return $texCache[$path]
}

function Load-ModelElements([string]$jsonPath, [System.Collections.Generic.List[RTPreviewRenderer+BoxDef]]$outList) {
    $m = Get-Content -Raw $jsonPath | ConvertFrom-Json
    $texMap = @{}
    foreach ($p in $m.textures.PSObject.Properties) { $texMap[$p.Name] = [string]$p.Value }
    function Resolve-Tex([string]$val) {
        while ($val.StartsWith('#')) { $val = $texMap[$val.Substring(1)] }
        return Load-Tex $val
    }
    foreach ($el in $m.elements) {
        $b = New-Object RTPreviewRenderer+BoxDef
        $b.X1 = [float]$el.from[0]; $b.Y1 = [float]$el.from[1]; $b.Z1 = [float]$el.from[2]
        $b.X2 = [float]$el.to[0];   $b.Y2 = [float]$el.to[1];   $b.Z2 = [float]$el.to[2]
        $shade = if ($null -ne $el.shade) { [bool]$el.shade } else { $true }
        foreach ($fp in $el.faces.PSObject.Properties) {
            $fv = $fp.Value
            $f = New-Object RTPreviewRenderer+FaceDef
            $f.Dir = $fp.Name
            $f.U1 = [float]$fv.uv[0]; $f.V1 = [float]$fv.uv[1]; $f.U2 = [float]$fv.uv[2]; $f.V2 = [float]$fv.uv[3]
            $f.Tex = Resolve-Tex ([string]$fv.texture)
            $f.TintIndex = if ($null -ne $fv.tintindex) { [int]$fv.tintindex } else { -1 }
            $f.Shade = $shade
            $b.Faces.Add($f)
        }
        $outList.Add($b)
    }
}

$boxes = New-Object 'System.Collections.Generic.List[RTPreviewRenderer+BoxDef]'
Load-ModelElements $basePath $boxes
Load-ModelElements $actPath  $boxes

$colors = @(
    @{ Name = 'Fluix (Default)'; Dark = 0x5a479e; Med = 0x915dcd; Bright = 0xe2a3e3 },
    @{ Name = 'Orange Cable';    Dark = 0xd9782f; Med = 0xeca23c; Bright = 0xf2ba49 },
    @{ Name = 'Cyan Cable';      Dark = 0x22b0ae; Med = 0x2fccb7; Bright = 0x65e8c9 },
    @{ Name = 'Red Cable';       Dark = 0xaa212b; Med = 0xd73e42; Bright = 0xf07665 }
)

$cardW = 360; $cardH = 225; $pad = 16
$boardW = $pad * 3 + $cardW * 2
$boardH = $pad * 3 + $cardH * 2 + 32

$board = New-Object System.Drawing.Bitmap $boardW, $boardH, ([System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
$g = [System.Drawing.Graphics]::FromImage($board)
$g.TextRenderingHint = [System.Drawing.Text.TextRenderingHint]::ClearTypeGridFit
$bgBoard = [System.Drawing.Color]::FromArgb(255, 22, 24, 32)
$bgCard  = [System.Drawing.Color]::FromArgb(255, 30, 33, 44)
$g.Clear($bgBoard)

$fHdr  = New-Object System.Drawing.Font('Segoe UI', 11, [System.Drawing.FontStyle]::Bold)
$fCard = New-Object System.Drawing.Font('Segoe UI', 10, [System.Drawing.FontStyle]::Bold)
$fSub  = New-Object System.Drawing.Font('Segoe UI', 8,  [System.Drawing.FontStyle]::Regular)
$brHdr = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 195, 205, 235))
$brTxt = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 242, 244, 250))
$brSub = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 155, 162, 184))
$brCrd = New-Object System.Drawing.SolidBrush $bgCard
$penB  = New-Object System.Drawing.Pen ([System.Drawing.Color]::FromArgb(255, 58, 63, 82)), 1

$g.DrawString('Reverse Terminal Live Isometric Preview (from common/src/main/resources)', $fHdr, $brHdr, $pad, 8)

for ($i = 0; $i -lt $colors.Count; $i++) {
    $c = $colors[$i]
    $col = $i % 2; $row = [int][Math]::Floor($i / 2)
    $x = $pad + $col * ($cardW + $pad)
    $y = 36 + $row * ($cardH + $pad)
    $cs = New-Object RTPreviewRenderer+ColorSet
    $cs.Dark = $c.Dark; $cs.Med = $c.Med; $cs.Bright = $c.Bright

    $g.FillRectangle($brCrd, $x, $y, $cardW, $cardH)
    $g.DrawRectangle($penB, $x, $y, $cardW - 1, $cardH - 1)
    $g.DrawString($c.Name, $fCard, $brTxt, $x + 10, $y + 8)

    $imgF = [RTPreviewRenderer]::Render($boxes, $cs, 170, 174, 145.0, 26.0, 9.0, $bgCard)
    $imgB = [RTPreviewRenderer]::Render($boxes, $cs, 170, 174, -35.0, 26.0, 9.0, $bgCard)
    $g.DrawImage($imgF, $x + 6,   $y + 30)
    $g.DrawImage($imgB, $x + 182, $y + 30)
    $g.DrawString('Attach Front (North)', $fSub, $brSub, $x + 42,  $y + 205)
    $g.DrawString('Cable Back (South)',   $fSub, $brSub, $x + 220, $y + 205)
    $imgF.Dispose(); $imgB.Dispose()
}

$board.Save($OutFile, [System.Drawing.Imaging.ImageFormat]::Png)
$g.Dispose(); $board.Dispose()
foreach ($t in $texCache.Values) { $t.Dispose() }
Write-Host "Preview updated: $OutFile"
