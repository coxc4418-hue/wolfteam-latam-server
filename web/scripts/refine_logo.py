import cv2
import numpy as np

input_path = r"C:\Users\Usuario\.gemini\antigravity-ide\brain\a342b663-2d98-4d4f-84d3-a652333ea591\.user_uploaded\media_1790825541568.jpg"
output_path = r"c:\Users\Usuario\Desktop\WebWT\public\logo.png"

img_bgr = cv2.imread(input_path)
h, w = img_bgr.shape[:2]
cx, cy = w / 2, h / 2

# Convert to HSV to detect saturation
hsv = cv2.cvtColor(img_bgr, cv2.COLOR_BGR2HSV)
saturation = hsv[:, :, 1]
value = hsv[:, :, 2]

# Distance from center
Y, X = np.ogrid[:h, :w]
dist = np.sqrt((X - cx)**2 + (Y - cy)**2)

# Read the current alpha mask we generated
current_rgba = cv2.imread(output_path, cv2.IMREAD_UNCHANGED)
alpha = current_rgba[:, :, 3].copy()

# The checkerboard squares outside dist > 350 have low saturation (pure gray/white)
# Checkerboard gray values: roughly 150-180 and 220-255, saturation < 25
is_neutral_gray = (saturation < 28) & (value > 120) & (dist > 340)

# Outside dist > 380, check if pixel is checkerboard
alpha[is_neutral_gray] = 0

# Also anything outside dist > 430 is definitely background
alpha[dist > 430] = 0

# Remove small floating connected components outside the main badge
num_labels, labels, stats, centroids = cv2.connectedComponentsWithStats((alpha > 128).astype(np.uint8))
# The largest component is the logo
largest_label = 1 + np.argmax(stats[1:, cv2.CC_STAT_AREA])

clean_mask = np.zeros_like(alpha)
clean_mask[labels == largest_label] = 255

# Smooth edges slightly
clean_mask = cv2.GaussianBlur(clean_mask, (3, 3), 0)

current_rgba[:, :, 3] = clean_mask
cv2.imwrite(output_path, current_rgba)
print("Refined logo with zero artifacts saved to:", output_path)
