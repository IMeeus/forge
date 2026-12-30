---
name: contribute
description: Offer one of our changes to Forge (alex-pod) to the main Forge project as a pull request. Use when Alex wants to contribute a change or fix to Forge.
---

One change from our list becomes one pull request at `Card-Forge/forge`. **Alex is the author** and answers for it. Reviewers turn down fixes that are big, in the wrong place, or that change how other cards are played: a **small** fix with its side effects known is what gets merged.

The list is "Could go to Forge" in `alex-pod/README.md`. GitHub can be read without a login through `https://api.github.com` (`search/issues?q=repo:Card-Forge/forge+<words>`, `repos/IMeeus/forge/actions/runs?branch=<branch>`), but only 60 times an hour: wait at least 3 minutes between looks at a test run.

## 1. Discuss

1. `git fetch upstream master`, and read all of Forge's rules as they are now, every time: `git show upstream/master:CONTRIBUTING.md`. Where they differ from this skill, they win.
2. Look up every change that is `offered`. Still open: tell Alex, and wait with a new one. Merged or closed: set its status with the reason, and remove its worktree and branch.
3. Compare the list with git: `git diff --name-only --diff-filter=M $(git merge-base HEAD upstream/master) -- 'forge-*'`. Tell Alex about a file that neither list of the README names.
4. Let Alex choose, with your recommendation: small, plainly wrong in Forge, easy to explain.
5. Check the choice. `upstream/master` still has the problem, and no pull request or issue, open or closed, already deals with it: search by class name and by what a player would notice.
6. Find the **origin**: the commit that made the code the way it is (`git log -S'<line>' -- '*<Class>.java'`, then read its diff). It shows whether this is a slip or a choice. A choice has a reason: find it before you call it a bug.

Done when Alex has chosen a change that Forge still needs and nobody else has offered, and you know its origin.

## 2. Make

    git worktree add ../forge-contribute -b <short-name> upstream/master

1. Write the fix there anew, against the code of `upstream/master`: ours can lean on our own classes. Fix the cause, the way the code around it does things, in as few lines as possible.
2. List the **side effects**: every card in `forge-gui/res/cardsfolder` that reaches the changed code, and which of them the AI now plays differently. Narrow the fix when one of those gets worse. Think of two players, four players and teams.
3. Write one test on `AITest`, in the existing test class for the subject if there is one: a board with real cards, and the AI's decision. Let it play the turn on from there too (`playUntilPhase`, `playUntilStackClear`) and check what happened on the board.
4. Run only that test, without the fix and with it. It must fail, then pass. If the bug doesn't show, stop and tell Alex.
5. Keep the test in the branch when it protects behavior that many cards share; otherwise it was only our proof.
6. Commit in the worktree.

For a change to speed, times before and after on different boards take the place of the test.

Java and Maven are in `alex-pod/.tools`. From the worktree: `mvn -pl forge-gui-desktop -am -Dtest=<class>#<test> -Dsurefire.failIfNoSpecifiedTests=false test`. Wait while a `sim.sh` run is going: a build slows down its decisions, and that changes games.

Done when the test has failed without the fix and passed with it, the side effects are listed, and `git diff upstream/master` shows only this fix and its test.

## 3. Offer

1. Give Alex one **briefing**, in plain words: what a player sees go wrong, why, what the fix does, its side effects, and the question a reviewer is most likely to ask. Under it the diff, and the title and text of the pull request.
2. The text is a few short paragraphs: the problem, its origin in one sentence with the commit when that shows it was a slip, the fix, its side effects, and how it was tested. It says who did what, such as "Claude Code wrote the fix and ran the test; not checked by hand". Only what really happened goes in.
3. Alex's "go" covers the text and the push. Then push the branch to `origin`, Alex's fork, where Forge's full tests (`Test build`) run by themselves in about 6 minutes.
4. If they fail, find out whether `upstream/master` fails too. A fix that has to change gets a new briefing and a new "go".
5. Once they are green, give Alex `https://github.com/Card-Forge/forge/compare/master...IMeeus:forge:<short-name>?expand=1&title=<title>&body=<text>`, both URL-encoded, so that the form is filled in. Give the text in a code block too, in case it isn't. Alex opens the pull request.
6. When it is open, read its page: the title, the whole text and only our commit are there. Then set the status in the README to `offered` with the link.

Done when the README has the link. What reviewers answer is outside this skill: Alex decides then.
