# Measuring a cup lid in 3D

This experimental rear-camera tool follows a **printed target or a measured textured rectangle**. It cannot see through the cup. A separate [3D dice experiment](SPATIAL_GUIDE.md) uses its motion to simulate a closed container. Keep the regular Live tracker for following a small patch in the image or measuring a length on a fixed plane.

## 1. Print two pages

Open **Setup → Save printable camera kit**. Choose a private folder. Print the two pages on **A4 at 100% or Actual size**. Turn off Fit, Shrink and borderless expansion.

- Measure the line between the first and last ticks on **each page** with an independent ruler. It should be 100 mm. Also check both dimensions of the checkerboard. If they differ from the print labels, correct your print settings and print again. The camera cannot detect uniform printer scaling from image fit alone.
- Page 1 has 9 by 7 squares, each 20 mm, covering 180 by 140 mm. Fasten it to a rigid flat surface and leave the white margin intact.
- Page 2 has a 40 mm lid square (ID 0), a 60 mm table square (ID 1) and a strip with two 30 mm squares (IDs 2 and 3) spaced 42 mm centre to centre. Check the black outside edges. Leave at least 5 mm of white around each target. Keep the strip in one piece.
- Stick **either** the single lid square **or** the entire strip flat on the lid. Centre the square or the midpoint of the strip directly over the cup centre. The target must move rigidly with the lid. Set aside the unused targets.

## 2. Calibrate the rear camera

1. Secure the phone on a stationary support with the rear lens facing the work area. Use even light. Keep the phone in one orientation. Open **Live**, allow camera access when prompted and choose **Calibrate and track in 3D** before selecting a planar scale. If a previous experiment is awaiting review, save or discard it first.
2. Show the full checkerboard and its white border. Hold still and tap **Capture board view**. Wait for the accepted view count to advance. Moving the board slowly between views helps you find the edges of the usable frame.
3. Take at least 12 different views. Vary the distance, move the board toward all four corners, then tilt it approximately 20–35° around each axis, in both directions. Keep the sheet flat. Duplicate, cropped or very small views may be rejected. Use **Undo view** for a bad capture.
4. Give the last two views new positions and tilts. The app reserves them to check the camera fit. Tap **Calculate calibration**. If it fails, check for blur, glare and bent paper, then add more varied views, up to 20 total. After each addition the last two again become the check views.
5. Review the fit and both check errors in pixels. A lower value means a closer fit to the observed corners. **Save calibration** before leaving the screen. Pick a name that identifies the device and orientation. No photos are saved.
6. Next time choose **Recheck saved calibration**, hold a large, tilted board still and tap the saved name. If prompted, match the camera settings or start again. A successful recheck does not certify scale. Recalibrate after any lens, focus or hardware change.

## 3. Record a short movement

1. Select **Single** or **Strip** to match your print. Both strip codes must be fully visible. Keep each marker sharp and surrounded by white, with all edges in frame. Use a slightly oblique view if the app finds two possible poses. Alternatively choose **Markerless · experimental** for a measured rectangular design with texture across the interior. Enter its top and side lengths, freeze the view and select the four corners clockwise from top left. The calibration board is still required.
2. For a table reference, secure ID 1 flat to the table and select **Use table reference**. Keep it visible and fixed. If the camera or table marker moves, stop, secure the setup and start another trial. Without the reference, phone motion can look like cup motion.
3. Put the checkerboard aside. Choose a maximum of 7, 15, 30 or 60 seconds. Once the target is recognized, tap **Record 3D motion**. Start with a stationary pause, slide the cup slowly, pause again and tap **Stop and review**. Capture also ends at 7,200 analyzed frames, an interruption or optional stillness detection. Frame rate varies. Optional recovery retains a partial private numeric recording across process death.
4. Use the timeline or **Previous** and **Next**. The graph shows one raw coordinate at a time. A gap means the app cannot establish the motion between observations. **Show filtered pose** needs enough consistent recent frames. Rejected poses and unsupported rates stay empty.
5. Save with **Save 3D track**. Reopen in **Journal** for review, **Export 3D motion CSV**, JSON or, for up to 240 frames within the size limit, a password-protected copy. CSV and JSON are readable by anyone with file access. The guided dice workflow saves motion automatically.

## 4. Check your measurements

Use a ruler independent of the print, two fixed stops and a stationary phone. Mark the same point on the cup at both stops and measure the straight-line separation. A 100 mm slide is a practical first trial. Keep lid height and angle constant. Select a stationary frame at the first stop and tap **Use this frame as start**. Select a stationary frame at the other stop and enter the ruler distance. The app reports the signed difference and absolute percentage error. These comparison values are temporary. Copy the measured distance, frame numbers and result into the save notes.

Repeat in both directions and at several depths. For height, use a rigid block of independently measured thickness. For angles, compare with a measured wedge. Record failed attempts as well as successful ones. A good horizontal measurement alone says little about vertical accuracy. [Scientific validation](SCIENTIFIC_VALIDATION.md) describes the assumptions and field checks.

## Reading the axes

Camera X and Y point right and down in the original sensor image. Z increases away from the lens. Screen rotation can change the apparent directions. Table X and Y follow the printed right and down directions of ID 1 as generated, with zero at its centre. Table Z points into the sheet, so an object above the table has **negative Z**. The lid target uses the same printed axes. Roll, pitch and yaw are display angles. Angular rates are about the parent coordinate axes.

All estimates depend on target dimensions, focus and a rigid camera. The sensitivity panel illustrates one assumed level of image noise. It does not measure actual uncertainty in your setup. The 3D tool cannot supply a trajectory to the planar dice forecast.

## Optional angle check on a computer

If you have an independent angle reference, export **3D motion CSV**, keep the file private and open PowerShell in the project folder. The [desktop checker](examples/check_pose.py) uses standard Python. Use frame numbers as displayed in Journal, including rejected frames. Supply the measured straight-line separation and shortest change of orientation from 0° to 180°. A stationary test uses zero for both. Choose still frames and use a fixture that holds the lid centre fixed for a pure rotation test.

For example, if the private CSV is in Downloads, the two frames are 10 and 90 and you measured a 100 mm slide with no turn, run the following command with your own filename and numbers.

```powershell
python examples/check_pose.py "$HOME\Downloads\physicsai-pose-1.csv" 10 90 --mm 100 --degrees 0
```

The output compares **raw** positions and unit quaternions. It reports estimated minus measured values and counts rejected frames and long intervals in the whole track. A negative distance error means the estimate was shorter. A turn of more than 180° or multiple revolutions cannot be reconstructed from just two poses. Keep the intermediate trajectory for that analysis.
