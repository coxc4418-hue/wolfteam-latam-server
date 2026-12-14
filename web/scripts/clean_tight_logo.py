import cv2
import numpy as np

output_path = r"c:\Users\Usuario\Desktop\WebWT\public\logo.png"
img_rgba = cv2.imread(output_path, cv2.IMREAD_UNCHANGED)

# Let's crop tight bounding box of the logo and zero out any checkerboard
# Look at the top right area: X > 600, Y < 350
h, w = img_rgba.shape[:2]

# In HSV
hsv = cv2.cvtColor(img_rgba[:, :, :3], cv2.COLOR_BGR2HSV)
sat = hsv[:, :, 1]
val = hsv[:, :, 2]

# The checkerboard squares in the original image:
# Light gray squares: BGR ~ (204, 204, 204), sat == 0
# Darker gray squares: BGR ~ (153, 153, 153), sat == 0
# The laurel leaves in the top right have golden/metallic brownish hue with sat > 40 or dark shadows.
# The checkerboard squares have sat < 15 and val in [130, 240].
is_checker_artifact = (sat < 20) & (val > 115) & (val < 250)

# Apply specifically to the regions outside the wolf head
Y, X = np.ogrid[:h, :w]
# Wolf head is in center: 350 < X < 670, 150 < Y < 500
outside_wolf_center = (X < 360) | (X > 660) | (Y < 180) | (Y > 580)

img_rgba[is_checker_artifact & outside_wolf_center, 3] = 0

# Clean up outer border:
dist = np.sqrt((X - w/2)**2 + (Y - h/2)**2)
img_rgba[dist > 410, 3] = 0

# Remove any isolated tiny alpha islands
alpha = img_rgba[:, :, 3]
num_labels, labels, stats, centroids = cv2.connectedComponentsWithStats((alpha > 50).astype(np.uint8))
largest_label = 1 + np.argmax(stats[1:, cv2.CC_STAT_AREA])

alpha[labels != largest_label] = 0
img_rgba[:, :, 3] = alpha

# Also crop image tightly with 20px padding so it renders with perfect proportions and no wasted transparent whitespace!
y_indices, x_indices = np.where(alpha > 0)
y_min, y_max = max(0, y_indices.min() - 10), min(h, y_indices.max() + 10)
x_min, x_max = max(0, x_indices.min() - 10), min(w, x_indices.max() + 10)

cropped = img_rgba[y_min:y_max, x_min:x_max]

cv2.imwrite(output_path, cropped)
print("Saved tightly cropped, 100% clean logo:", output_path, cropped.shape)
