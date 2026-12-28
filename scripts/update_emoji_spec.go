package main

/*
Golang script to automated update process in emoji_spec.txt file
How to use it:
	go run scripts/update_emoji_spec.go https://unicode.org/Public/emoji/latest/emoji-test.txt app/src/main/assets/emoji_spec.txt
Arguments (passed to the script, excluding the `.go` file path):
First argument: url to emoji-test.txt
Second argument: path to emoji_spec.txt
*/

import (
	"bufio"
	"fmt"
	"io"
	"net/http"
	"os"
	"regexp"
	"strings"
)

// baseName returns the name of the base emoji by removing the skin tones from a variant's name.
func baseName(fullName string) string {
	before, after, found := strings.Cut(fullName, ": ")
	if !found {
		return fullName
	}
	allFeatures := strings.Split(after, ", ")
	features := []string{}
	for _, feature := range allFeatures {
		if !strings.HasSuffix(feature, "skin tone") {
			features = append(features, feature)
		}
	}
	if len(features) == 0 {
		return before
	}
	return before + ": " + strings.Join(features, ", ")
}

// Downloads unicode from given url, returns response body as string.
func downloadUnicode(url string) (string, error) {
	resp, err := http.Get(url)
	if err != nil {
		return "", err
	}
	defer resp.Body.Close()
	if resp.StatusCode != http.StatusOK {
		return "", fmt.Errorf("wrong response status: %d ", resp.StatusCode)
	}
	body, err := io.ReadAll(resp.Body)
	if err != nil {
		return "", err
	}
	return string(body), nil
}

// Removes variant selector.
func normalizeEmoji(emoji string) string {
	return strings.ReplaceAll(emoji, "\uFE0F", "")
}

// Returns functionally 'set' of emojis that are in emoji_spec.txt.
func loadExistingEmoji(path string) (map[string]struct{}, error) {
	file, err := os.Open(path)
	if err != nil {
		return nil, err
	}
	defer file.Close()

	have := make(map[string]struct{})

	scanner := bufio.NewScanner(file)

	for scanner.Scan() {
		line := strings.TrimSpace(scanner.Text())

		if line == "" || strings.HasPrefix(line, "[") {
			continue
		}

		if !strings.Contains(line, ";;") {
			continue
		}

		emoji := strings.Split(line, ";;")[0]
		emoji = normalizeEmoji(emoji)

		have[emoji] = struct{}{}
	}

	if err := scanner.Err(); err != nil {
		return nil, err
	}

	return have, nil
}

// Group maps unicode group names to match section names in emoji_spec.txt.
var groups = map[string]string{
	"Smileys & Emotion": "smileys_emotion",
	"People & Body":     "people_body",
	"Animals & Nature":  "animals_nature",
	"Food & Drink":      "food_drink",
	"Travel & Places":   "travel_places",
	"Activities":        "activities",
	"Objects":           "objects",
	"Symbols":           "symbols",
	"Flags":             "flags",
}
var (
	groupRe = regexp.MustCompile(`^# group: (.*)$`)                                                //Matches unicode group headers.
	emojiRe = regexp.MustCompile(`^[0-9A-F ]+;\s*fully-qualified\s+#\s+(\S+)\s+(E[\d.]+)\s+(.*)$`) //Matches fully qualified emoji.
	skinRe  = regexp.MustCompile(`[\x{1F3FB}-\x{1F3FF}]`)                                          //Matches skin tone modifiers.
)

// Base emoji with skin tone variants.
type Entry struct {
	Emoji    string
	Variants []string
}
type MissingEmojis struct {
	newBases    map[string][]*Entry
	newVariants map[string][]string
	orphans     int
}

// Returns emojis from Unicode list that are not present in emoji_spec.txt.
func findMissing(text string, existing map[string]struct{}) MissingEmojis {
	result := MissingEmojis{
		newBases:    make(map[string][]*Entry),
		newVariants: make(map[string][]string),
	}
	newByName := make(map[string]*Entry)
	existingByName := make(map[string]string)
	category := ""
	for _, line := range strings.Split(text, "\n") {

		if m := groupRe.FindStringSubmatch(line); m != nil {
			category = groups[m[1]]
			continue
		}
		m := emojiRe.FindStringSubmatch(line)
		if m == nil || category == "" {
			continue
		}

		emoji := m[1]
		name := m[3]
		isVariant := skinRe.MatchString(emoji)
		if !isVariant {

			if _, ok := existing[normalizeEmoji(emoji)]; ok {
				existingByName[name] = emoji
			} else {
				e := &Entry{Emoji: emoji}
				newByName[name] = e
				result.newBases[category] = append(result.newBases[category], e)
			}
			continue
		}
		if _, ok := existing[normalizeEmoji(emoji)]; ok {
			continue
		}
		base := baseName(name)
		if e, ok := newByName[base]; ok {
			e.Variants = append(e.Variants, emoji)
		} else if baseEmoji, ok := existingByName[base]; ok {
			result.newVariants[normalizeEmoji(baseEmoji)] = append(
				result.newVariants[normalizeEmoji(baseEmoji)],
				emoji,
			)
		} else {
			result.orphans++
		}

	}
	return result
}

// Inserts missing emojis into emoji_spec.txt.
func insertMissing(path string, missing MissingEmojis) (int, error) {
	data, err := os.ReadFile(path)
	if err != nil {
		return 0, err
	}
	lines := strings.Split(strings.TrimRight(string(data), "\n"), "\n")

	var out []string
	section := ""
	lastIdx := -1
	added := 0
	variants := missing.newVariants

	flush := func() {
		entries, ok := missing.newBases[section]
		if !ok || lastIdx < 0 {
			return
		}
		var newLines []string
		for _, e := range entries {
			newLines = append(newLines, e.Emoji+";;")
			for _, v := range e.Variants {
				newLines = append(newLines, "\t"+v+";;")
			}
			added += len(e.Variants)
			added++
		}
		tail := append([]string{}, out[lastIdx:]...)
		out = append(out[:lastIdx], newLines...)
		out = append(out, tail...)
		delete(missing.newBases, section)
	}

	for _, line := range lines {
		if strings.HasPrefix(line, "[") {
			flush()
			section = strings.Trim(strings.TrimSpace(line), "[]")
			out = append(out, line)
			lastIdx = len(out)
			continue
		}
		out = append(out, line)
		if strings.Contains(line, ";;") {
			emoji := strings.Split(line, ";;")[0]
			emoji = strings.TrimSpace(emoji)
			emoji = normalizeEmoji(emoji)

			if newVariants, ok := variants[emoji]; ok {
				for _, variant := range newVariants {
					out = append(out, "\t"+variant+";;")
					added++
				}
				delete(variants, emoji)
			}
		}
		if section != "" && strings.TrimSpace(line) != "" {
			lastIdx = len(out)
		}
	}
	flush()
	if len(variants) > 0 {
		return 0, fmt.Errorf("base emojis for variants not found: %v", variants)
	}
	if len(missing.newBases) > 0 {
		return 0, fmt.Errorf("sections not found in file: %v", missing.newBases)
	}
	if added == 0 {
		return 0, nil
	}
	err = os.WriteFile(path, []byte(strings.Join(out, "\n")+"\n"), 0o644)
	return added, err
}

func main() {

	if len(os.Args) < 3 {
		fmt.Println("usage: go run update_emoji_spec.go <emoji-test.txt URL> <emoji_spec.txt>")
		os.Exit(1)
	}
	url, specPath := os.Args[1], os.Args[2]

	text, err := downloadUnicode(url)
	if err != nil {
		fmt.Println("Error:", err)
		os.Exit(1)
	}
	existing, err := loadExistingEmoji(specPath)
	if err != nil {
		fmt.Println("Error:", err)
		os.Exit(1)
	}

	missing := findMissing(text, existing)
	if len(missing.newBases) == 0 && len(missing.newVariants) == 0 {
		fmt.Println("No missing emojis.")
		return
	}
	if missing.orphans > 0 {
		fmt.Printf("Warning: %d variants have no base emoji and were skipped.\n", missing.orphans)
	}
	added, err := insertMissing(specPath, missing)
	if err != nil {
		fmt.Println("Error:", err)
		os.Exit(1)
	}
	fmt.Printf("Added %d emojis.\n", added)

}
