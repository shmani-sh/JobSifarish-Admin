package com.jobSifarish.admin.service.impl;

import com.jobSifarish.admin.service.AdminMessageServices;
import com.jobSifarish.message.dao.MessageDAO;
import com.jobSifarish.message.entity.MessageDO;
import com.jobSifarish.message.service.MessageService;
import com.jobSifarish.shared.constant.Constants;
import com.jobSifarish.user.dao.UserDAO;
import com.jobSifarish.user.entity.UserDO;
import com.jobSifarish.util.CommonUtils;
import com.jobSifarish.util.HashIdUtil;
import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminMessageServicesImpl implements AdminMessageServices {

    private static final Logger logger = LoggerFactory.getLogger(AdminMessageServicesImpl.class);

    @Autowired
    private UserDAO userDAO;

    @Autowired
    private MessageDAO messageDAO;

    @Autowired
    private MessageService messageService;

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<String> getMessageList(String requestBody) {
        JSONObject outputObject = new JSONObject();
        try {
            JSONObject requestObject = new JSONObject(requestBody);
            JSONArray dataObject = new JSONArray();
            JSONObject pageDetailsObject = new JSONObject();

            String senderId = requestObject.optString(Constants.SENDER_EMAIL);
            if (senderId == null || senderId.isBlank()) {
                senderId = requestObject.optString("senderEmail");
                if (senderId == null || senderId.isBlank()) {
                    senderId = requestObject.optString("senderId");
                }
            }
            String receivedId = requestObject.optString(Constants.RECIEVER_EMAIL);
            if (receivedId == null || receivedId.isBlank()) {
                receivedId = requestObject.optString("receiverEmail");
                if (receivedId == null || receivedId.isBlank()) {
                    receivedId = requestObject.optString("receiverEmail");
                    if (receivedId == null || receivedId.isBlank()) {
                        receivedId = requestObject.optString("receiverId");
                        if (receivedId == null || receivedId.isBlank()) {
                            receivedId = requestObject.optString("receiverId");
                        }
                    }
                }
            }

            String conversationId = requestObject.optString("conversationId");
            if (conversationId == null || conversationId.isBlank()) {
                conversationId = requestObject.optString("chatRoomId");
            }

            int pageNo = requestObject.optInt(Constants.PAGE_NO, 1);
            int noOfRecords = requestObject.optInt(Constants.NO_OF_RECORDS, 20);
            if (pageNo < 1) pageNo = 1;
            if (noOfRecords < 1 || noOfRecords > 100) noOfRecords = 20;

            // PageRequest is 0-indexed in Spring Data
            Pageable pageRequest = PageRequest.of(pageNo - 1, noOfRecords, Sort.by(Sort.Direction.DESC, "sendTime"));
            Page<MessageDO> messageDOs = null;

            if (conversationId != null && !conversationId.isBlank()) {
                messageDOs = messageDAO.findAllMessagesByChatRoomIdForAdmin(conversationId, pageRequest);
            } else if (senderId != null && receivedId != null && !senderId.isBlank() && !receivedId.isBlank()) {
                UserDO senderDO = resolveUser(senderId);
                UserDO receiverDO = resolveUser(receivedId);

                if (senderDO != null && receiverDO != null) {
                    messageDOs = messageDAO.findAllMessagesBetweenUsersForAdmin(senderDO, receiverDO, pageRequest);
                }
            } else {
                messageDOs = messageDAO.findAll(pageRequest);
            }

            if (messageDOs != null) {
                messageService.getMessageJSONObject(messageDOs, dataObject);
                CommonUtils.setPageDetails(pageNo, noOfRecords, messageDOs.getTotalElements(),
                        messageDOs.getTotalPages(), pageDetailsObject);
            }

            outputObject.put(Constants.DATA, dataObject);
            outputObject.put(Constants.PAGE_DETAILS, pageDetailsObject);
            outputObject.put(Constants.MESSAGE, "Details fetched successfully");
            outputObject.put(Constants.STATUS, HttpStatus.OK);
        } catch (Exception exception) {
            logger.error("Error in getMessageList: ", exception);
            return CommonUtils.getResponseJsonAndHttpStatusCode(outputObject, exception);
        }
        return new ResponseEntity<>(outputObject.toString(), HttpStatus.OK);
    }

    private UserDO resolveUser(String identifier) {
        if (identifier == null || identifier.isBlank()) return null;
        if (identifier.contains("@")) {
            UserDO u = userDAO.findByEmailAddress(identifier);
            if (u == null) u = userDAO.findByEmailAddressVerified(identifier);
            return u;
        }
        Long uid = HashIdUtil.decode(identifier);
        if (uid == null) {
            try {
                uid = Long.parseLong(identifier);
            } catch (Exception ignored) {
            }
        }
        if (uid != null) {
            return userDAO.findById(uid).orElse(null);
        }
        return null;
    }

}
