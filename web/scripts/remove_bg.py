import cv2
import numpy as np
from PIL import Image

input_path = r"C:\Users\Usuario\.gemini\antigravity-ide\brain\a342b663-2d98-4d4f-84d3-a652333ea591\.user_uploaded\media_1790825541568.jpg"
output_path = r"c:\Users\Usuario\Desktop\WebWT\public\logo.png"

# Read image
img_bgr = cv2.imread(input_path)
h, w = img_bgr.shape[:2]

# The logo is in the center with a simulated checkerboard background.
# The checkerboard consists of neutral gray/white squares.
# Let's inspect the corners:
corners = [
    img_bgr[10:50, 10:50],
    img_bgr[10:50, w-50:w-10],
    img_bgr[h-50:h-10, 10:50],
    img_bgr[h-50:h-10, w-50:w-10]
]

# We can also use GrabCut or contour detection.
# Let's see the center of the emblem: (cx, cy) = (w//2, h//2)
# Emblem radius is roughly ~420 pixels (since diameter is ~840 in a 1024x1019 image)

# Let's use GrabCut with a rectangular bounding box around the emblem
# Bounding box of the emblem:
rect = (150, 140, 724, 739)
mask = np.zeros(img_bgr.shape[:2], np.uint8)
bgdModel = np.zeros((1, 65), np.float64)
fgdModel = np.zeros((1, 65), np.float64)

# Run GrabCut
cv2.grabCut(img_bgr, mask, rect, bgdModel, fgdModel, 5, cv2.GC_INIT_WITH_RECT)

# Also enforce that corners/outer margins are definitely background:
# Any pixel farther than distance R from center can be definitely background if outside badge
Y, X = np.ogrid[:h, :w]
dist_from_center = np.sqrt((X - w/2)**2 + (Y - h/2)**2)
# The badge gear outer teeth reach around radius 400-430 px.
# Beyond 450 px from center is 100% background!
mask[dist_from_center > 445] = cv2.GC_BGD

# Run 3 more iterations with refined mask
cv2.grabCut(img_bgr, mask, None, bgdModel, fgdModel, 3, cv2.GC_INIT_WITH_MASK)

# Final mask: where mask is FG or PR_FG
mask2 = np.where((mask == 2) | (mask == 0), 0, 1).astype('uint8')

# Let's smooth the edge of mask2 with a slight blur for clean anti-aliasing
mask2_blurred = cv2.GaussianBlur(mask2.astype(np.float32), (5, 5), 0)
alpha = (mask2_blurred * 255).astype(np.uint8)

# Create BGRA image
b, g, r = cv2.split(img_bgr)
rgba = cv2.merge([b, g, r, alpha])

cv2.imwrite(output_path, rgba)
print("Successfully generated:", output_path)
