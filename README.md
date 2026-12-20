# Pack storage branch
`pack/*.partNN` are the pack zips cut into 90 MB pieces (GitHub refuses single files over 100 MB).
The workflow `pack` joins them and publishes ONE download per zip on the release **pack-latest**
(Releases page of this repo -> pack-latest -> Assets). To publish a new version: replace the parts, change `pack/READY`, push.
Join by hand: `cat SHOOTER_v30.zip.part* > SHOOTER_v30.zip`
