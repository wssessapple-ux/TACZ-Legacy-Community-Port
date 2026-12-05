# =============================================================================
# TACZ-Legacy 弹药箱 / 弹药库贴图程序化生成脚本（原创像素绘制，无第三方素材）
#
# 产物（覆盖回 src/main/resources/assets/tacz/ 原命名，模型/代码零改动）：
#   textures/block/ammo_storage.png          64x64  铁档弹药库
#   textures/block/ammo_storage_gold.png    64x64  金档弹药库
#   textures/block/ammo_storage_diamond.png 64x64  钻档弹药库
#   textures/item/ammo_box_empty.png         32x32  手持箱-空
#   textures/item/ammo_box_normal.png        32x32  手持箱-普通
#   textures/item/ammo_box_filled.png        32x32  手持箱-满
#
# 方块模型为单立方体，六面各采 16x16 局部块（UV 见 models/block/ammo_storage.json）：
#   north  -> ( 0, 0)   east   -> ( 0,16)
#   south  -> (16, 0)   west   -> (16,16)
#   up     -> ( 0,32)   down   -> (32, 0)
#
# 用法：
#   预览（写到 tools/preview，不入库）：
#     pwsh -File tools/gen_ammo_assets.ps1 -Stage preview
#   入库（覆盖 src 下原文件）：
#     pwsh -File tools/gen_ammo_assets.ps1 -Stage final
# =============================================================================

param(
    [ValidateSet('preview', 'final')]
    [string]$Stage = 'preview'
)

Add-Type -AssemblyName System.Drawing

$RepoRoot = Split-Path -Parent $PSScriptRoot
if ($Stage -eq 'preview') {
    $BlockOut = Join-Path $PSScriptRoot 'preview'
    $ItemOut  = Join-Path $PSScriptRoot 'preview'
} else {
    $BlockOut = Join-Path $RepoRoot 'src\main\resources\assets\tacz\textures\block'
    $ItemOut  = Join-Path $RepoRoot 'src\main\resources\assets\tacz\textures\item'
}
New-Item -ItemType Directory -Force -Path $BlockOut | Out-Null
New-Item -ItemType Directory -Force -Path $ItemOut | Out-Null

# -----------------------------------------------------------------------------
# 调色板（三档）。每项为 RGB 三元组。
# -----------------------------------------------------------------------------
$Palettes = @{
    iron = @{
        border      = @(58, 62, 58)    # 铁灰边框
        borderLight = @(96, 100, 96)
        panel       = @(74, 92, 58)    # 军绿主面
        panelDark   = @(56, 70, 44)
        panelLight  = @(92, 110, 70)
        rivet       = @(150, 150, 145)
        brass       = @(196, 150, 60)  # 弹头铜色
        shell       = @(120, 82, 42)   # 弹壳
    }
    gold = @{
        border      = @(70, 54, 30)
        borderLight = @(116, 92, 50)
        panel       = @(150, 110, 52)  # 金棕主面
        panelDark   = @(116, 84, 38)
        panelLight  = @(182, 138, 72)
        rivet       = @(210, 180, 120)
        brass       = @(214, 168, 70)
        shell       = @(130, 90, 46)
    }
    diamond = @{
        border      = @(34, 60, 64)
        borderLight = @(66, 104, 110)
        panel       = @(58, 124, 132)  # 青蓝主面
        panelDark   = @(44, 96, 104)
        panelLight  = @(84, 150, 158)
        rivet       = @(170, 220, 224)
        brass       = @(196, 150, 60)
        shell       = @(120, 82, 42)
    }
}

function New-Pen([int[]]$rgb) {
    return [System.Drawing.Color]::FromArgb(255, $rgb[0], $rgb[1], $rgb[2])
}

# 在 64x64 画布上画一个 16x16 局部块（立面 / 顶面 / 底面）
function Draw-BlockFace($bmp, [int]$ox, [int]$oy, [string]$kind, $pal) {
    $px = $bmp ; # Bitmap
    $cBorder      = New-Pen $pal.border
    $cBorderLight = New-Pen $pal.borderLight
    $cPanel       = New-Pen $pal.panel
    $cPanelDark   = New-Pen $pal.panelDark
    $cPanelLight  = New-Pen $pal.panelLight
    $cRivet       = New-Pen $pal.rivet

    for ($y = 0; $y -lt 16; $y++) {
        for ($x = 0; $x -lt 16; $x++) {
            $color = $cPanel
            $edge = ($x -eq 0 -or $x -eq 15 -or $y -eq 0 -or $y -eq 15)

            if ($kind -eq 'side') {
                if ($edge) {
                    $color = $cBorder
                } elseif (($x -eq 1 -or $x -eq 14) -and ($y -eq 1 -or $y -eq 14)) {
                    $color = $cRivet
                } elseif ($y -eq 7 -or $y -eq 8) {
                    $color = $cPanelDark          # 中部加固横档
                } elseif ($x -eq 1) {
                    $color = $cPanelLight         # 左高光
                } elseif ($x -eq 14) {
                    $color = $cPanelDark          # 右暗边
                } else {
                    $color = $cPanel
                }
            }
            elseif ($kind -eq 'up') {
                if ($edge) {
                    $color = $cBorder
                } elseif (($x -eq 1 -or $x -eq 14) -and ($y -eq 1 -or $y -eq 14)) {
                    $color = $cRivet
                } elseif ($x -eq 5 -or $x -eq 10) {
                    $color = $cPanelDark          # 两条加强筋
                } else {
                    $color = $cPanelLight
                }
            }
            else { # down
                if ($edge) {
                    $color = $cBorder
                } else {
                    $color = $cPanelDark
                }
            }
            $px.SetPixel($ox + $x, $oy + $y, $color)
        }
    }
}

# 生成一张 64x64 方块贴图
function New-BlockTexture($pal) {
    $bmp = New-Object System.Drawing.Bitmap(64, 64)
    # 六面采样块（与模型 UV 对齐）
    Draw-BlockFace $bmp  0  0 'side' $pal  # north
    Draw-BlockFace $bmp  0 16 'side' $pal  # east
    Draw-BlockFace $bmp 16  0 'side' $pal  # south
    Draw-BlockFace $bmp 16 16 'side' $pal  # west
    Draw-BlockFace $bmp  0 32 'up'   $pal  # up
    Draw-BlockFace $bmp 32  0 'down' $pal  # down
    return $bmp
}

# 生成一张 32x32 手持箱图标
function New-ItemTexture($pal, [string]$state) {
    $bmp = New-Object System.Drawing.Bitmap(32, 32)
    $cBorder      = New-Pen $pal.border
    $cBorderLight = New-Pen $pal.borderLight
    $cPanel       = New-Pen $pal.panel
    $cPanelDark   = New-Pen $pal.panelDark
    $cPanelLight  = New-Pen $pal.panelLight
    $cRivet       = New-Pen $pal.rivet
    $cBrass       = New-Pen $pal.brass
    $cShell       = New-Pen $pal.shell
    $cTransparent = [System.Drawing.Color]::FromArgb(0, 0, 0, 0)

    # 箱体范围 x3..28, y4..28
    for ($y = 0; $y -lt 32; $y++) {
        for ($x = 0; $x -lt 32; $x++) {
            $color = $cTransparent
            $inBox = ($x -ge 3 -and $x -le 28 -and $y -ge 4 -and $y -le 28)
            if ($inBox) {
                $edge = ($x -eq 3 -or $x -eq 28 -or $y -eq 4 -or $y -eq 28)
                if ($edge) {
                    $color = $cBorder
                } elseif (($x -eq 5 -or $x -eq 26) -and ($y -eq 5 -or $y -eq 27)) {
                    $color = $cRivet                                  # 四角铆钉
                } elseif ($y -eq 6) {
                    $color = $cPanelDark                              # 箱盖缝
                } elseif ($x -eq 4) {
                    $color = $cPanelLight                             # 左高光
                } elseif ($x -eq 27) {
                    $color = $cPanelDark                              # 右暗边
                } else {
                    if ($state -eq 'empty') { $color = $cPanelDark }
                    else                     { $color = $cPanel }
                }
                # empty：中央凹陷空槽（空膛）
                if ($state -eq 'empty' -and $x -ge 11 -and $x -le 20 -and $y -ge 13 -and $y -le 19) {
                    if ($x -eq 11 -or $x -eq 20 -or $y -eq 13 -or $y -eq 19) {
                        $color = $cBorder
                    } else {
                        $color = [System.Drawing.Color]::FromArgb(255, 28, 34, 22)
                    }
                }
                # 中央锁扣
                if ($x -ge 14 -and $x -le 17 -and $y -ge 21 -and $y -le 24) {
                    $color = $cBorderLight
                }
            }
            $bmp.SetPixel($x, $y, $color)
        }
    }

    # filled：顶部一排子弹头（铜弹头朝上 y4..5，弹壳在下 y6）
    if ($state -eq 'filled') {
        foreach ($bx in 7, 12, 17, 22, 27) {
            $bmp.SetPixel($bx,     4, $cBrass)
            $bmp.SetPixel($bx + 1, 4, $cBrass)
            $bmp.SetPixel($bx,     5, $cBrass)
            $bmp.SetPixel($bx + 1, 5, $cBrass)
            $bmp.SetPixel($bx,     6, $cShell)
            $bmp.SetPixel($bx + 1, 6, $cShell)
        }
    }
    return $bmp
}

# -----------------------------------------------------------------------------
# 出图
# -----------------------------------------------------------------------------
$blockFiles = @{
    iron    = 'ammo_storage.png'
    gold    = 'ammo_storage_gold.png'
    diamond = 'ammo_storage_diamond.png'
}
$itemFiles = @('ammo_box_empty.png', 'ammo_box_normal.png', 'ammo_box_filled.png')
$itemStates = @('empty', 'normal', 'filled')

foreach ($tier in @('iron', 'gold', 'diamond')) {
    $bmp = New-BlockTexture $Palettes[$tier]
    $out = Join-Path $BlockOut $blockFiles[$tier]
    $bmp.Save($out, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    Write-Host "block: $out"
}

for ($i = 0; $i -lt 3; $i++) {
    $bmp = New-ItemTexture $Palettes.iron $itemStates[$i]
    $out = Join-Path $ItemOut $itemFiles[$i]
    $bmp.Save($out, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    Write-Host "item : $out"
}

Write-Host "done ($Stage)"
