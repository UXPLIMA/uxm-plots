# Turkish without its letters

The whole Turkish message file was typed without Turkish letters. A player set to Turkish read "alindi" for
alındı, "uyeler" for üyeler, and "kimse bir sey soylememis" for kimse bir şey söylememiş. About 730 lines were
affected; only the header comment had its letters.

No test saw it. The language guards ask whether every key is present in every language and whether every
line is read. None of them asks what the words are. It was found by booting a scratch server and running
`/plot info` as a bot set to Turkish.

The fix was a word map written by hand, one word at a time, applied only to quoted values, the quoted
arguments of tags, and comments. Keys, tags and placeholders were left as they were. Three kinds of word
needed care:

- A word that is two words: "su an" is şu an, and "su akisi" (water flow) stays su. Handled as phrases.
- A capital I that stood for İ ("Izin", "Ilk", "Iki") is not a map entry, because the lower-case word was
  already right. The guard below found these.
- A vowel harmony pass (a back vowel followed by i, or o or u followed by e) found six words the map had
  passed wrongly.

`TurkishIsWrittenInItsOwnLettersTest` makes two checks:

- At least 80 per cent of the Turkish lines of five words or more must carry a Turkish letter. The count now
  is about 94 per cent, and a folded file scores zero.
- No word may appear both with its letters and without them. The one real pair, şu and su, is listed with
  what each one means.

A server that already extracted the old file keeps it, because a copy on disk is never overwritten.
Nothing has shipped yet. A scratch server needs `messages/messages_tr.conf` deleted to get the new text.
