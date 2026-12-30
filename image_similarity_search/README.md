# Image Similarity Search

A **Streamlit** app that finds the most similar images in a collection, using classic computer vision algorithms from **OpenCV**. Written in **Python**.

![Butterfly photos with their most similar matches, found with SIFT](docs/search_results.jpg)

## How it works

1. Detect keypoints and descriptors in each greyscale image with SIFT, KAZE, AKAZE, ORB or BRISK.
2. Match descriptors between two images with a FLANN nearest-neighbour search.
3. Keep a match only if it is clearly better than the second-best one (Lowe's ratio test, threshold 0.7).
4. Score the pair as the number of good matches divided by the smaller number of keypoints.

The app can also draw the keypoints in one image, or the matches between two. Here SIFT matches a photo with an upside-down copy:

![Lines connecting matching points in a photo and its upside-down copy](docs/matches.jpg)

## Results

Time to process 6,500 butterfly images:

| Algorithm | Time |
|---|---|
| ORB | 12.4 s |
| SIFT | 39.6 s |
| AKAZE | 42.7 s |
| BRISK | 57.1 s |
| KAZE | 81.7 s |

ORB was the fastest, but SIFT was the most accurate: its top match was the right species for 7 of 8 test images. The full [report](report.pdf) is in Czech.

## Running it

```bash
pip install -r requirements.txt
cd src
streamlit run app.py
```

Sample images are included. You can also upload your own as `.zip` files.
