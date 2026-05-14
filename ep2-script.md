Here’s your exact script with the **[pause] lines removed** and nothing else changed:

---

Last time, we built a chatbot that could answer real questions.

It could read company policy.

It could give grounded answers.

But it had one big problem.

It forgot everything.

I could say:

“My name is Maya.”

And then immediately ask:

“What’s my name?”

And it had no idea.

So in this video, we’re fixing that.

This is part two of the series where we’re turning this into a real AI application.

Last time we gave it knowledge.

This time, we’re giving it memory.

And this is an important shift.

Because memory is what turns a chatbot into something that actually feels interactive.

Without it, every request is isolated.

With it, you get a conversation.

Let’s look at what’s actually changing.

Before, the flow looked like this:

A request comes in.

We run a similarity search in Oracle Vector Store.

We add that context to the prompt.

And the model answers.

Now, we’re adding one more piece.

We store the conversation history in Oracle.

And we include that history in every new request.

So now we have two different kinds of memory:

Knowledge memory — that’s RAG.

And conversation memory — that’s what we’re adding here.

And the important thing is:

These are completely different problems.

RAG helps the model know things.

Memory helps the model remember what *you* said.

Alright, let’s look at the code.

The first change is just adding a dependency.

We add:

spring-ai-starter-model-chat-memory-repository-jdbc

That gives us a JDBC-backed memory store.

And in our case, that means Oracle.

Next, we enable it in configuration.

We set:

initialize-schema: always

And that creates a table in Oracle.

SPRING_AI_CHAT_MEMORY.

And this is where things get interesting.

Because now, memory is not some in-memory structure.

It’s actual persisted data.

Now we define the ChatMemory bean.

We use a MessageWindowChatMemory.

Backed by a JdbcChatMemoryRepository.

And we set a max message window.

In this case, 100 messages.

So what we’re doing here is simple.

We’re saying:

Store messages in Oracle.

And replay the last N messages on every request.

Next, we wire this into the ChatClient.

We add a new advisor:

MessageChatMemoryAdvisor.

And we keep the existing one:

QuestionAnswerAdvisor.

So now, every request does two things:

It loads previous messages from Oracle.

And it retrieves relevant documents from the vector store.

That’s the key idea.

We didn’t replace anything.

We just layered memory on top.

The last piece is the conversation ID.

We pass a header:

X-Conversation-Id

And we attach that to the request.

That’s what scopes the memory.

Without it, everything would mix together.

Alright, let’s try it.

First, let’s replay the failure from last time.

“My name is Maya.”

“What’s my name?”

Now it works.

And this is the moment where it starts to feel like an actual assistant.

But there’s something more important happening here.

This isn’t just remembering.

It’s remembering correctly.

Let’s try a second conversation.

New conversation ID.

“What’s my name?”

And it doesn’t know.

So memory is not global.

It’s scoped.

That’s a really important design detail.

Because in a real system, you don’t want users leaking into each other’s context.

Now let’s look at persistence.

If I restart the application…

And send the same request with the same conversation ID…

It still remembers.

And this is where Oracle really matters.

Because we’re not storing memory in the application.

We’re storing it in the database.

That means:

It survives restarts.

It scales with your data.

And it behaves like the rest of your backend.

One more thing I like to show here is the actual data.

If we look at the SPRING_AI_CHAT_MEMORY table…

These are just rows.

Messages, timestamps, conversation IDs.

There’s no magic.

This is just state management.

And that’s the key takeaway for this video.

We didn’t make the model smarter.

We just gave the system somewhere to store context.

So now we have:

RAG for knowledge.

And Oracle-backed memory for conversations.

And together, that gets us much closer to something real.

But we’re still missing something important.

The assistant can answer questions.

And now it can remember context.

But it still can’t *do* anything.

It can’t look up an order.

It can’t trigger a workflow.

It can’t take an action.

That’s what we’ll fix next.

In the next video, we’ll start connecting this to real business data and actions.

The repo is linked below if you want to try this yourself.

And next, we make it do something useful.
